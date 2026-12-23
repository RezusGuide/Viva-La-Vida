# Стадия 4 «Понимание»: латунь и всё после — горелка ифрита, пар, поезда, корабли Aeronautics, мехи, пушки,
# кушетка имплантов, нефть, электричество. Приходит заражение (Spore открывается на этой стадии: protection.sporeOpenStage).
import sys

g = sys.modules["__main__"]
CRAFT, BLOCK, FIND, ANY, MOB = g.CRAFT, g.BLOCK, g.FIND, g.ANY, g.MOB
LOOK = [{"type": "look"}]

SPORE_MOBS = ["inf_human", "inf_villager", "inf_pillager", "inf_vindicator", "inf_evoker", "inf_witch", "inf_wanderer", "inf_drowned",
              "inf_husk", "inf_player", "inf_hazmat", "inf_diseased_villager", "inf_contruct"]
SPORE_EVOLVED = ["knight", "griefer", "slasher", "leaper", "spitter", "bloater", "braiomil", "busser", "howler", "stalker", "lacerator",
                 "scamper", "volatile", "licker", "brute", "ogre", "scavenger", "thorn", "plagued", "bairn", "biobloob", "saugling",
                 "naiad", "wendigo", "hollen", "jagd", "mephitic", "inebriater", "specter", "delusioner", "chemist", "conductor", "reaper",
                 "umarmed", "stahl", "gargoyle", "gorgon", "hvindicator", "protector", "vanguard", "verva"]
SPORE_GIANTS = ["proto", "hindenburg", "howitzer", "sieger", "gazenbreacher", "hohlfresser", "leviathan", "kraken", "usurper", "verfall",
                "mound", "reconstructor", "hivetumor", "vigil", "nuclea", "grober", "gastgaber", "braurei", "brot", "inquisitor",
                "hevoker", "claw"]


def recipe(*ids):  # узнаётся по ингредиентам именно этих рецептов — ключ группы, а не любая мелочь из неё
    return [{"type": "ingredients", "recipe": r} for r in ids]


def take(*ids):  # подобрать именно эти предметы
    return [{"type": "pickup", "item": i} for i in ids]


def build(b, S):
    k = b.k
    # ===== латунь =====
    k("brass", S, ["create:brass_ingot", "create:brass_nugget", "create:brass_sheet", "create:brass_block", "create:brass_casing", "create:brass_hand"],
      take("create:brass_ingot"),
      ("Латунь", "Медь и цинк, сплавленные жаром горелки всполоха. Из латуни — всё точное: механизмы, трубы, датчики.",
       "Медь и цинк в чаше. Но обычного огня мало."),
      ("Brass", "Copper and zinc fused by the heat of a blaze burner. Everything precise is made of brass: mechanisms, tubes, sensors.",
       "Copper and zinc in a basin. But ordinary fire is not enough."))
    k("blaze_burner", S, ["create:blaze_burner", "create:empty_blaze_burner", "create:blaze_cake", "create:blaze_cake_base"],
      recipe("create:crafting/kinetics/empty_blaze_burner")
      + take("create:blaze_burner")
      + [{"type": "look"}],
      ("Горелка всполоха", "Пойманный всполох греет чашу. Покорми его тортом, и пламя станет синим и жарче.",
       "Огненный стержень ещё тёплый. А если поймать живого?"),
      ("Blaze Burner", "A captured blaze heats the basin. Feed it cake, and the flame turns blue and hotter.",
       "The blaze rod is still warm. What if you catch a living one?"))
    k("steam_engine", S, ["create:steam_engine", "create:steam_whistle", "create:flywheel", "bits_n_bobs:flywheel_bearing"],
      recipe("create:crafting/kinetics/steam_engine")
      + [{"type": "look"}],
      ("Паровой двигатель", "Вода в баке кипит, пар толкает поршень. Сила как у десятка колёс, и река больше не нужна.",
       "Вода над огнём кипит и рвётся наружу. Куда девать эту силу?"),
      ("Steam Engine", "Water boils in the tank, steam pushes the piston. The strength of a dozen wheels, and no river needed.",
       "Water over fire boils and wants out. Where can that force go?"))
    k("precision_parts", S, ["create:precision_mechanism", "create:electron_tube"],
      recipe("create:crafting/materials/electron_tube")
      + take("create:precision_mechanism")
      + [{"type": "look_player"}],
      ("Точная механика", "Механизм из латуни и шестерёнок и электронная лампа: без них не собрать ничего сложного.",
       "Латуни много. Что из неё собрать тонкое?"),
      ("Precision Parts", "A mechanism of brass and cogs, and an electron tube: nothing complex can be built without them.",
       "Plenty of brass. What fine thing can you build from it?"))
    k("brass_logistics", S, ["create:brass_funnel", "create:brass_tunnel", "create:smart_chute", "create:smart_fluid_pipe", "create:content_observer",
        "create:stockpile_switch", "create:filter", "create:attribute_filter", "create:factory_gauge", "create:display_link",
        "create:display_board", "create:nixie_tube", "create_connected:brass_chute", "create_connected:brass_gearbox",
        "create_connected:vertical_brass_gearbox", "create_connected:control_chip", "create_connected:inventory_access_port",
        "create_connected:inventory_bridge", "createshufflefilter:*", "create_pattern_schematics:*", "dndesires:smart_hopper"],
      recipe("create:crafting/logistics/brass_funnel", "create:crafting/kinetics/smart_chute", "create:crafting/logistics/content_observer")
      + [{"type": "look_player"}],
      ("Умная логистика", "Воронка пропускает только нужное, датчик следит за запасом. Завод сам знает, чего ему не хватает.",
       "Лента везёт всё подряд. Как отобрать только нужное?"),
      ("Smart Logistics", "A funnel lets through only what is needed, a gauge watches the stock. The factory knows by itself what it lacks.",
       "The belt carries everything. How do you pick out only what is needed?"))
    k("mechanical_arm", S, ["create:mechanical_arm"], BLOCK,
      ("Механическая рука", "Берёт с одного места и кладёт в другое — по порядку, который ты задашь.",
       "Перекладывать вещи из ящика в машину — работа для руки. Не твоей."),
      ("Mechanical Arm", "It takes from one place and puts in another — in the order you set.",
       "Moving things from a box to a machine is a job for a hand. Not yours."))
    k("mechanical_roller", S, ["create:mechanical_roller"], CRAFT,
      ("Механический каток", "Едет на постройке и ровняет землю под собой: мостит дорогу, засыпает ямы.",
       "Дорога через холмы — сотни блоков вручную."),
      ("Mechanical Roller", "It rides on a structure and levels the ground beneath: paves a road, fills the pits.",
       "A road through the hills — hundreds of blocks by hand."))
    k("chocolate", S, ["create:bar_of_chocolate", "create:chocolate_glazed_berries", "create:chocolate_bucket", "create:builders_tea", "create_confectionery:bar_of_*",
        "create_confectionery:full_*", "create_confectionery:*_candy", "create_confectionery:*marshm*", "create_confectionery:caramel_bucket",
        "create_confectionery:*chocolate_bucket", "create_confectionery:hot_chocolate_bottle", "create_confectionery:soothing_hot_chocolate",
        "create_confectionery:the_bright_side", "create_confectionery:gingerbread_man", "create_confectionery:candy_cane",
        "create_confectionery:*glazed_berries"],
      take("create:bar_of_chocolate", "create:chocolate_bucket", "create:builders_tea", "create:chocolate_glazed_berries",
           "create_confectionery:bar_of_caramel", "create_confectionery:bar_of_white_chocolate", "create_confectionery:bar_of_black_chocolate",
           "create_confectionery:bar_of_ruby_chocolate"),
      ("Шоколад, карамель и чай", "Чаша, огонь и немного терпения: шоколад бывает тёмным, белым и рубиновым. Чай строителя к нему заварен крепко.",
       "Какао в чаше не тает. Огня мало."),
      ("Chocolate, Caramel and Tea", "A basin, a fire and a little patience: chocolate comes dark, white and ruby. Builder's tea goes with it, brewed strong.",
       "Cocoa will not melt in the basin. There is not enough fire."))
    k("deployer", S, ["create:deployer"], BLOCK,
      ("Манипулятор", "Механическая рука с предметом: ставит, бьёт, жмёт кнопки и собирает детали за тебя.",
       "Машина умеет крутить. А нажать на кнопку?"),
      ("Deployer", "A mechanical hand holding an item: it places, hits, presses buttons and assembles parts for you.",
       "The machine can turn. But can it press a button?"))
    k("mechanical_crafter", S, ["create:mechanical_crafter", "create:crafter_slot_cover"],
      recipe("create:crafting/kinetics/mechanical_crafter")
      + [{"type": "look"}],
      ("Механический верстак", "Решётка верстаков, которые крафтят большие вещи и делают это сами.",
       "Некоторые вещи не помещаются на обычный верстак."),
      ("Mechanical Crafter", "A grid of crafters that make big things, and do it on their own.", "Some things do not fit on an ordinary crafting table."))
    k("crushing_wheels", S, ["create:crushing_wheel", "dndecor:*_crushing_wheel", "create:crushed_raw_iron", "create:crushed_raw_gold", "create:crushed_raw_copper",
        "create:crushed_raw_zinc", "create:crushed_raw_tin", "create:crushed_raw_silver", "create:crushed_raw_nickel",
        "create:crushed_raw_aluminum", "create:cinder_flour", "create:powdered_obsidian"],
      take("create:crushing_wheel")
      + [{"type": "look"}],
      ("Дробильные колёса", "Из той же руды металла выходит больше: раздроби, промой, переплавь. Колесо такое большое, что собрать его может только машина.",
       "Руду можно не только плавить. А если раздавить?"),
      ("Crushing Wheels", "The same ore gives more metal: crush it, wash it, smelt it. The wheel is so big that only a machine can put it together.",
       "Ore can be more than smelted. What if you crush it?"),
      exclude=["dndecor:basalt_crushing_wheel"])
    k("sequenced_kinetics", S, ["create:sequenced_gearshift", "create:rotation_speed_controller", "create:adjustable_chain_gearshift", "create:clockwork_bearing",
        "create:elevator_pulley", "create:elevator_contact", "create:pulse_repeater", "create:pulse_extender", "create:pulse_timer",
        "create_connected:sequenced_pulse_generator", "create_connected:overstress_clutch", "create_connected:kinetic_bridge",
        "create_connected:redstone_link_wildcard", "create_connected:kinetic_battery", "create_connected:charged_kinetic_battery",
        "extra_gauges:*_gauge", "extra_gauges:display_collector", "dndesires:omni_*", "createtransmission:transmission_chain"],
      recipe("create:crafting/kinetics/sequenced_gearshift", "create:crafting/kinetics/rotation_speed_controller",
             "create:crafting/kinetics/elevator_pulley")
      + [{"type": "look_player"}],
      ("Тонкая настройка", "Программируемый переключатель, регулятор скорости, лифт, часы на подшипнике и счётчики сигналов.",
       "Машина работает, но всегда одинаково. Как сказать ей, что делать по шагам?"),
      ("Fine Tuning", "A programmable gearshift, a speed controller, an elevator, a clockwork bearing and signal counters.",
       "The machine works, but always the same way. How do you tell it what to do step by step?"))
    k("brass_gadgets", S, ["create:extendo_grip", "create:wand_of_symmetry", "create:linked_controller", "create:potato_cannon", "dndesires:handheld_drill",
        "dndesires:gatling_breaker", "dndesires:spud_sentry", "dndesires:stirling_engine", "creatorsword:creator_sword",
        "creatorsword:flywheel_mace", "creatorsword:precision_*", "create_tweaked_controllers:tweaked_linked_controller",
        "createcobblestone:mechanical_generator"],
      recipe("create:mechanical_crafting/extendo_grip", "create:mechanical_crafting/potato_cannon", "create:mechanical_crafting/wand_of_symmetry")
      + [{"type": "look_player"}],
      ("Латунные приспособления", "Длинная рука достанет до крыши, жезл построит вторую половину дома сам, а картошка летит дальше, чем кажется.",
       "Рука не достаёт до верхней полки. А если её удлинить?"),
      ("Brass Gadgets", "A long arm reaches the roof, a wand builds the other half of the house, and a potato flies farther than you think.",
       "Your hand cannot reach the top shelf. What if you lengthen it?"))
    k("liquid_enchanting", S, ["create_enchantment_industry:*"],
      recipe("create_enchantment_industry:crafting/printer")
      + [{"type": "look"}],
      ("Зачарование машиной", "Горелка всполоха с книгой зачаровывает вещи на ленте, принтер копирует книги.",
       "Опыт в баке есть. Может ли машина сама вложить его в меч?"),
      ("Machine Enchanting", "A blaze burner with a book enchants items on a belt, a printer copies books.",
       "There is experience in the tank. Can a machine put it into a sword by itself?"),
      exclude=["create_enchantment_industry:creative_*", "create_enchantment_industry:*super*"])
    # ===== поезда =====
    k("trains", S, ["create:track", "create:track_station", "create:track_signal", "create:track_observer", "create:controls", "create:schedule", "create:train_door",
        "create:train_trapdoor", "create:contraption_controls"],
      recipe("create:crafting/kinetics/track_station", "create:crafting/kinetics/controls")
      + take("create:track")
      + [{"type": "look"}],
      ("Поезда", "Собери вагон из блоков, и он поедет по расписанию. Опоздать теперь можно по-настоящему.",
       "Вагонетки малы. А если целый дом поставить на рельсы?"),
      ("Trains", "Build a car from blocks, and it will run on schedule. Now you can truly be late.",
       "Minecarts are small. What if you put a whole house on rails?"))
    k("couplers", S, ["railways:*coupler", "railways:*buffer", "railways:link_and_pin*", "railways:semaphore", "railways:conductor_whistle", "railways:conductor_vent",
        "railways:handcar", "railways:fuel_tank", "railways:portable_fuel_interface", "railways:remote_lens", "railways:benchcart",
        "railways:jukeboxcart"],
      recipe("railways:crafting/semaphore", "railways:crafting/conductor_whistle", "railways:crafting/handcar")
      + [{"type": "look"}, {"type": "look_player"}],
      ("Сцепки и семафоры", "Сцепка держит вагоны вместе, семафор не даёт поездам встретиться. Свисток просто приятно слышать.",
       "Вагоны едут, но связать их нечем."),
      ("Couplers and Semaphores", "A coupler keeps the cars together, a semaphore keeps trains apart. The whistle is simply nice to hear.",
       "The carriages run, but nothing links them."),
      exclude=["railways:wooden_headstock*"])
    k("conductor", S, ["railways:*conductor_cap"],
      [{"type": "pickup"}, {"type": "look"}],
      ("Кондуктор", "Медная игрушка в фуражке водит поезд и открывает двери по сигналу свистка.",
       "Поезд есть, а машиниста нет."),
      ("Conductor", "A copper toy in a cap drives the train and opens doors when you blow the whistle.", "You have a train, but no driver."),
      entities=["railways:conductor"])
    k("hypertube", S, ["create_hypertube:*"],
      recipe("create_hypertube:hypertube")
      + [{"type": "look"}],
      ("Гипертруба", "Прозрачная труба несёт тебя по базе быстрее любой вагонетки. Шапку лучше придержать.",
       "От склада до мастерской идти слишком долго."),
      ("Hypertube", "A clear tube carries you across the base faster than any minecart. Better hold on to your hat.",
       "Walking from the store to the workshop takes too long."))
    # ===== в воздух: Aeronautics и Simulated =====
    k("levitite", S, ["aeronautics:levitite", "aeronautics:pearlescent_levitite", "aeronautics:levitite_blend_bucket",
                      "aeronautics:end_stone_powder", "hotstuff:redstone_levitite", "create_dragons_plus:levitite_fragile_fluid_tank"],
      take("aeronautics:levitite", "aeronautics:end_stone_powder", "aeronautics:pearlescent_levitite")
      + [{"type": "look"}],
      ("Левитит", "Сплав, который падает вверх. Чем его больше, тем тяжелее корабль, который он удержит.",
       "Камень Края лёгкий. Что, если сделать его ещё легче?"),
      ("Levitite", "An alloy that falls upward. The more of it there is, the heavier the ship it can hold.",
       "End stone is light. What if you made it lighter still?"))
    k("physics_assembly", S, ["simulated:physics_assembler", "simulated:contraption_diagram", "simulated:honey_glue", "simulated:docking_connector", "simulated:engine_assembly"],
      recipe("simulated:physics_assembler")
      + [{"type": "look"}],
      ("Сборщик физики", "Превращает постройку в живое тело: у неё есть вес, инерция и центр тяжести.",
       "Постройка стоит как приклеенная. А если она будет падать и плыть?"),
      ("Physics Assembler", "It turns a structure into a living body: it has weight, inertia and a centre of mass.",
       "The structure stands as if glued. What if it could fall and float?"))
    k("envelopes", S, ["aeronautics:*envelope*", "aeronautics:adjustable_burner", "aeronautics:steam_vent"],
      recipe("aeronautics:adjustable_burner", "aeronautics:steam_vent")
      + [{"type": "look"}],
      ("Оболочка аэростата", "Горячий воздух или пар в оболочке поднимают корабль. Горелкой — регулируешь высоту.",
       "Дым от костра поднимается. Можно ли его поймать в мешок?"),
      ("Balloon Envelope", "Hot air or steam in an envelope lifts the ship. A burner sets the height.",
       "Smoke from a fire rises. Can you catch it in a bag?"))
    k("propellers", S, ["aeronautics:propeller_bearing", "aeronautics:gyroscopic_propeller_bearing", "aeronautics:smart_propeller",
                        "aeronautics:wooden_propeller", "aeronautics:andesite_propeller", "aeronautics:aviators_goggles",
                        "aeronautics:mounted_potato_cannon", "synaxis:propeller", "synaxis:propeller_blade"],
      recipe("aeronautics:propeller_bearing")
      + [{"type": "look"}, {"type": "look_player"}],
      ("Пропеллеры", "Подшипник пропеллера с лопастями тянет корабль вперёд, гироскоп держит его ровно.",
       "Корабль висит в воздухе. Как его толкнуть?"),
      ("Propellers", "A propeller bearing with blades pulls the ship forward, a gyroscope keeps it level.", "The ship hangs in the air. How do you push it?"))
    k("ship_sensors", S, ["simulated:altitude_sensor", "simulated:gimbal_sensor", "simulated:optical_sensor", "simulated:laser_sensor",
                          "simulated:laser_pointer", "simulated:velocity_sensor", "simulated:navigation_table"],
      recipe("simulated:gimbal_sensor", "simulated:optical_sensor", "simulated:navigation_table")
      + [{"type": "look_player"}],
      ("Датчики корабля", "Высотомер, гироскоп, лазер и штурманский стол: корабль знает, где он и куда летит.",
       "Корабль летит вслепую."),
      ("Ship Sensors", "Altimeter, gimbal, laser and a navigation table: the ship knows where it is and where it goes.", "The ship flies blind."))
    k("ship_controls", S, ["simulated:steering_wheel", "simulated:throttle_lever", "simulated:*_handle", "simulated:linked_typewriter",
        "simulated:directional_linked_receiver", "simulated:modulating_linked_receiver", "simulated:redstone_accumulator",
        "simulated:redstone_inductor", "aeroworks:*", "dashpanels:*"],
      recipe("simulated:throttle_lever")
      + [{"type": "look"}, {"type": "look_player"}],
      ("Мостик корабля", "Штурвал, газ, педали, приборы. До сих пор корабль нёс тебя, теперь ты ведёшь корабль.",
       "Пропеллеры есть. Как ими править?"),
      ("The Ship's Bridge", "A wheel, a throttle, pedals, gauges. Until now the ship carried you; now you steer the ship.",
       "You have propellers. How do you steer them?"))
    k("ship_mechanics", S, ["simulated:swivel_bearing", "simulated:torsion_spring", "simulated:spring", "simulated:rope_winch",
                            "simulated:rope_connector", "simulated:rope_coupling", "simulated:auger_shaft", "simulated:auger_cog",
                            "simulated:analog_transmission", "simulated:directional_gearshift", "simulated:*_portable_engine",
                            "simulated:plunger_launcher", "simulated:redstone_magnet", "simulated:gyroscopic_mechanism",
                            "simulated:*_symmetric_sail", "hotstuff:*", "compactflap:*"],
      recipe("simulated:analog_transmission")
      + take("simulated:gyroscopic_mechanism")
      + [{"type": "look"}, {"type": "look_player"}],
      ("Механика кораблей", "Поворотный подшипник, пружины, лебёдка, магнит и переносной двигатель.",
       "Корабль собран, но ничего в нём не двигается."),
      ("Ship Mechanics", "A swivel bearing, springs, a winch, a magnet and a portable engine.", "The ship is built, but nothing on it moves."))
    k("hydraulics", S, ["aeronautics_utility_objects:*", "linearbearing:*", "kineticgrip:*"],
      recipe("aeronautics_utility_objects:damping_stress_bearing", "aeronautics_utility_objects:hydraulic_hinge_head",
             "aeronautics_utility_objects:hydraulic_rod", "aeronautics_utility_objects:universal_joint_rod2", "kineticgrip:grip_handle",
             "linearbearing:magnetic_port")
      + [{"type": "look"}],
      ("Гидравлика", "Цилиндры, шарниры и линейный подшипник: сложить крыло, выдвинуть шасси.",
       "Вращение есть. А как толкать по прямой?"),
      ("Hydraulics", "Cylinders, hinges and a linear bearing: fold a wing, extend the landing gear.", "You have rotation. How do you push in a straight line?"),
      exclude=["aeronautics_utility_objects:creative_*"])
    k("jet_engines", S, ["aeroengineering:engine_*", "aeroengineering:large_engine_fan", "aeroengineering:airflow_*", "aeroengineering:aviation_kerosene_bucket",
        "aeroengineering:gas_turbine_gearbox", "aeroengineering:copycat_engine_*", "aeroengineering:folding_landing_gear_bearing",
        "aeroengineering:turboshaft_gearbox", "aeroengineering:vector_bearing", "aeroengineering:propeller_pitch_controller"],
      recipe("aeroengineering:engine_compressor", "aeroengineering:engine_combustor", "aeroengineering:engine_fan")
      + [{"type": "look"}],
      ("Реактивный двигатель", "Компрессор, камера сгорания, турбина и форсаж на авиационном керосине.",
       "Пропеллер быстр, но этого мало."),
      ("Jet Engine", "A compressor, a combustor, a turbine and an afterburner on aviation kerosene.", "A propeller is fast, but not fast enough."))
    k("missiles", S, ["aeroengineering:*missile*", "aeroengineering:airborne_radar", "aeroengineering:hud_display",
                      "aeroengineering:coordinate_form"],
      recipe("aeroengineering:missile_assembly_station")
      + [{"type": "look"}],
      ("Ракеты", "Сборочный стол ракет, тяга и бортовой радар: ракета сама найдёт цель.", "Пушка бьёт прямо. А цель уходит."),
      ("Missiles", "A missile assembly station, thrusters and an airborne radar: the missile finds its own target.",
       "A cannon fires straight. And the target dodges."))
    k("thrusters", S, ["createthrusters:*thruster*", "createthrusters:thruster_*", "createthrusters:*_bearing", "createthrusters:fuel_oxidizer",
                       "createthrusters:*solid_fuel", "createthrusters:blackstone_*", "createthrusters:propulsion_upgrade_*",
                       "createthrusters:industrial_motor", "createthrusters:alternator", "createthrusters:andesite_cable",
                       "createthrusters:*ratchet_cogwheel", "createthrusters:*gearbox", "createthrusters:*gearshift",
                       "createthrusters:*variable_transmission", "createthrusters:scissor_*", "createthrusters:physics_gantry_*",
                       "createthrusters:powered_zipline", "createthrusters:rope_knot", "createthrusters:claw",
                       "createthrusters:entity_launcher", "createthrusters:processing_upgrade_*", "createthrusters:smart_*"],
      recipe("createthrusters:thruster_bearing", "createthrusters:fuel_oxidizer")
      + [{"type": "look"}, {"type": "look_player"}],
      ("Маневровые двигатели", "Двигатели на топливе и окислителе: тяга в любую сторону без пропеллера.",
       "Пропеллер толкает только вперёд."),
      ("Thrusters", "Engines on fuel and oxidizer: thrust in any direction without a propeller.", "A propeller only pushes forward."),
      exclude=("createthrusters:creative_*", "createthrusters:oxidized_creative_blaze_cake"))
    k("ship_computers", S, ["createthrusters:*"],
      recipe("createthrusters:contraption_network_linker", "createthrusters:analogue_joystick", "createthrusters:worker_pod")
      + [{"type": "look_player"}],
      ("Бортовой компьютер", "Процессоры, память, диски и голограмма мира: корабль ведёт себя сам.",
       "Корабль большой, а пилот один."),
      ("Ship Computer", "Processors, memory, disks and a world hologram: the ship flies itself.", "The ship is big and there is one pilot."),
      exclude=("createthrusters:creative_*", "createthrusters:oxidized_creative_blaze_cake",
               "createthrusters:music_disc_*"))
    k("flight_control", S, ["create_flight_control:*"],
      recipe("create_flight_control:flight_control_redstone_proxy")
      + take("create_flight_control:flight_control_computer", "create_flight_control:control_unit")
      + [{"type": "look_player"}],
      ("Автопилот", "Компьютер полёта держит высоту и курс, векторные двигатели ведут корабль по маршруту.",
       "Держать штурвал часами устаёшь."),
      ("Autopilot", "A flight computer holds altitude and heading, vector thrusters fly the ship along a route.",
       "Holding the wheel for hours is tiring."),
      exclude=("create_flight_control:creative_*", "create_flight_control:smart_vector_ion_thruster*"))
    k("platinum", S, ["createpropulsion:platinum_*", "createpropulsion:raw_platinum*", "createpropulsion:*platinum_ore",
                      "createpropulsion:crushed_raw_platinum", "create:crushed_raw_platinum", "createpropulsion:*platinum_casing",
                      "createpropulsion:tempered*"],
      take("createpropulsion:raw_platinum", "createpropulsion:platinum_ore", "createpropulsion:deepslate_platinum_ore", "createpropulsion:platinum_ingot"),
      ("Платина", "Тугоплавкий металл из глубин: из него — баки и двигатели, которые выдерживают жар.",
       "Глубоко под землёй — тусклая белая руда."),
      ("Platinum", "A heat-proof metal from the depths: it makes tanks and engines that withstand the heat.",
       "Deep underground — a dull white ore."))
    k("propulsion", S, ["createpropulsion:*"],
      recipe("createpropulsion:crafting/liquid_burner", "createpropulsion:crafting/stirling_engine")
      + [{"type": "look"}],
      ("Реактивная тяга", "Двигатели на твёрдом и жидком топливе, крылья и лидар. Корабль больше не спрашивает разрешения у ветра.",
       "Винт шумит и еле тянет. Кораблю нужна сила побольше."),
      ("Jet Thrust", "Engines on solid and liquid fuel, wings and a lidar. The ship no longer asks the wind for permission.",
       "The propeller is loud and barely pulls. The ship needs more force."),
      exclude=("createpropulsion:creative_*", "createpropulsion:ion_thruster", "createpropulsion:vector_thruster",
               # устаревшие адаптеры наклона: в 2.1 без текстуры (чёрно-фиолетовые), их заменили новые — решение 16.12
               "createpropulsion:tilt_adapter", "createpropulsion:advanced_tilt_adapter"))
    # ===== на земле и под водой =====
    k("wheels", S, ["offroad:*", "create_lnl:*", "offroadstepup:*"],
      recipe("offroad:wheel_mount")
      + [{"type": "look"}],
      ("Колёса", "Шины, крепления и подъёмник: машина едет по любой земле.", "Корабль летает. А по земле?"),
      ("Wheels", "Tyres, mounts and a lift: the vehicle drives over any ground.", "The ship flies. What about the ground?"))
    k("tracks", S, ["tracks:*"],
      recipe("tracks:track_mount")
      + [{"type": "look"}],
      ("Гусеницы", "Гусеница с ведущим колесом пройдёт там, где колесо застрянет.", "Колёса вязнут в болоте."),
      ("Caterpillar Tracks", "A track with a drive wheel goes where a wheel would get stuck.", "Wheels sink into the swamp."))
    k("walkers", S, ["let_it_walk:walker_core", "let_it_walk:leg_*", "let_it_walk:claw_foot", "let_it_walk:climbing_foot", "let_it_walk:jet_foot",
        "let_it_walk:jet_mount", "let_it_walk:connector_block", "let_it_walk:control_board", "let_it_walk:control_desk",
        "let_it_walk:pilot_controls", "let_it_walk:remote_pilot_controller", "let_it_walk:limb_positioner", "let_it_walk:signal_lever",
        "let_it_walk:cord", "let_it_walk:cord_anchor", "let_it_walk:allay_vessel", "let_it_walk:amethyst_link", "let_it_walk:amethyst_kammerton"],
      recipe("let_it_walk:crafting/walker_core", "let_it_walk:crafting/leg_hinge", "let_it_walk:crafting/pilot_controls")
      + [{"type": "look"}],
      ("Шагоход", "Суставы, ступни и ядро ходьбы: машина на ногах лезет в гору и по стенам.",
       "Колёса не лезут на скалу. А ноги?"),
      ("Walker", "Joints, feet and a walker core: a machine on legs climbs hills and walls.", "Wheels cannot climb a cliff. Can legs?"))
    k("submarines", S, ["create_submarine:*"],
      recipe("create_submarine:oxygen_diffuser", "create_submarine:electrolyzer", "create_submarine:sonar")
      + [{"type": "look"}],
      ("Подлодка", "Балластные цистерны, сонар, кислород и винт: корабль под водой.", "Под водой что-то есть. Как туда спуститься надолго?"),
      ("Submarine", "Ballast tanks, sonar, oxygen and a propeller: a ship underwater.", "There is something under the water. How do you go down there for long?"),
      exclude=["create_submarine:creative_*"])
    k("high_seas", S, ["create_high_seas:anchor", "create_high_seas:boat_engine", "create_high_seas:buoy", "create_high_seas:oar_of_boat", "create_high_seas:rudder",
        "create_high_seas:seaglide", "create_high_seas:white_sail", "create_high_seas:wind_vane"],
      recipe("create_high_seas:rudder")
      + [{"type": "look"}],
      ("Морское дело", "Якорь, руль, вёсла, буй и лодочный мотор.", "Корабль на воде крутится от ветра."),
      ("Seafaring", "An anchor, a rudder, oars, a buoy and a boat engine.", "The ship on the water spins in the wind."),
      exclude=["create_high_seas:white_sail"])
    # Create: The Abyss в реестре сервера полной сборки нет (не грузится) — знания нет
    k("cables_and_links", S, ["drivebysable:*", "vsfluidlink:*", "create_aeronautics_throwable_rope_connector:mounted_rope_launcher",
        "create_aeronautics_throwable_rope_connector:rope_connector_launcher",
        "create_aeronautics_throwable_rope_connector:throwable_rope_connector"],
      recipe("drivebysable:cable_hub", "vsfluidlink:crafting/hose_connector")
      + [{"type": "look"}],
      ("Кабели и шланги", "Кабельные шины, шланги и цепи между кораблями: сигнал, вещи и жидкость на ходу.",
       "Два корабля рядом, но живут каждый сам по себе."),
      ("Cables and Hoses", "Cable buses, hoses and chains between ships: signal, items and fluid on the move.",
       "Two ships side by side, but each lives on its own."),
      exclude=["drivebysable:cable", "drivebysable:cable_io_bus"])
    k("synaxis", S, ["synaxis:*"],
      recipe("synaxis:camera", "synaxis:kinetic_resistor", "synaxis:compact_flap", "synaxis:hydraulic")
      + [{"type": "look"}],
      ("Думающие схемы", "Машина получает рассудок: сама считает, сравнивает и держит равновесие, и всё это без красной пыли.",
       "Сигнал знает только «да» и «нет». А машине нужно «чуть-чуть»."),
      ("Thinking Circuits", "The machine gets a mind: it counts, compares and keeps its balance, all without red dust.",
       "A signal knows only “yes” and “no”. The machine needs “a little”."))
    k("structure_tools", S, ["create_aeronautics_toolgun:*", "buildinggadgets2:*", "sinfyukesmod:physics_knife"],
      recipe("create_aeronautics_toolgun:magnetic_gun")
      + [{"type": "look_player"}],
      ("Строительные гаджеты", "Магнитная пушка носит постройки, гаджеты строят, копируют и разбирают по шаблону.",
       "Палочка ставит ряд. А если нужен целый этаж?"),
      ("Building Gadgets", "A magnetic gun carries structures, gadgets build, copy and dismantle by template.",
       "A wand places a row. What if you need a whole floor?"),
      exclude=["create_aeronautics_toolgun:creative_*", "buildinggadgets2:*creative*"])
    k("ship_blueprints", S, ["sable_schematic_api:blueprint_manuscript", "sable_schematic_api:blueprint_table", "sable_schematic_api:blueprint_tool",
        "sable_schematic_api:blueprint_cannon", "sable_schematic_api:honey_welder", "sable_schematic_api:camera", "sable_schematic_api:film",
        "sable_schematic_api:film_printer", "sable_schematic_api:projector", "sable_schematic_api:projector_base",
        "sable_schematic_api:projector_screen", "sable_schematic_api:projector_screen_locator"],
      recipe("sable_schematic_api:honey_welder", "sable_schematic_api:camera")
      + [{"type": "look"}],
      ("Чертежи кораблей", "Удачный корабль больше не в единственном числе: рукопись его запомнит, а медовый сварщик соберёт заново. Камера снимет на память.",
       "Корабль вышел удачным. А если нужен ещё один?"),
      ("Ship Blueprints", "A good ship is no longer one of a kind: a manuscript remembers it and a honey welder builds it again. A camera keeps the memory.",
       "The ship turned out well. What if you need one more?"))
    k("air_freight", S, ["create_aeronautics_automated_logistics:*"],
      recipe("create_aeronautics_automated_logistics:airship_station", "create_aeronautics_automated_logistics:ship_transponder")
      + [{"type": "look"}],
      ("Воздушные перевозки", "Корабль больше не ждёт тебя у штурвала. Причал, маяк на борту, расписание, и груз уходит в небо сам.",
       "Корабль летает, только пока ты у штурвала."),
      ("Air Freight", "The ship no longer waits for you at the wheel. A dock, a transponder on board, a schedule, and the cargo takes to the sky by itself.",
       "The ship flies only while you hold the wheel."))
    k("bee_couriers", S, ["create_mobile_packages:*"],
      recipe("create_mobile_packages:mobile_packager")
      + [{"type": "look"}],
      ("Пчёлы-курьеры", "Механическая пчела заберёт посылку из порта и найдёт тебя, где бы ты ни был. Не кусается.",
       "Посылки доходят до базы. А до тебя?"),
      ("Courier Bees", "A mechanical bee picks up a package at its port and finds you wherever you are. It does not sting.",
       "Packages reach the base. What about you?"),
      entities=["create_mobile_packages:robo_bee"])
    k("coasters", S, ["simulatedcoasters:coaster_anchorpoint", "simulatedcoasters:coaster_cart", "simulatedcoasters:coaster_track",
        "coastersengineered:coaster_observer", "coastersengineered:linear_motor", "coastersengineered:linear_motor_controller",
        "coastersengineered:splashdown_scoop"],
      recipe("coastersengineered:linear_motor_controller")
      + take("simulatedcoasters:coaster_track")
      + [{"type": "look"}],
      ("Американские горки", "Рельсы петлёй, тележка и мотор, который её разгоняет. Пользы никакой. Зато крик слышно на всю долину.",
       "Корабли, заводы, война. А просто прокатиться?"),
      ("Roller Coaster", "Looping track, a cart and a motor to speed it up. It is no use at all. But the whole valley hears the screams.",
       "Ships, factories, war. How about just a ride?"))
    # ===== энергия и топливо =====
    k("oil", S, ["createdieselgenerators:pumpjack_*", "createdieselgenerators:oil_scanner", "createdieselgenerators:*_bucket",
        "createdieselgenerators:distillation_controller", "createdieselgenerators:bulk_fermenter", "createdieselgenerators:canister",
        "createdieselgenerators:oil_barrel", "createdieselgenerators:basin_lid", "createdieselgenerators:mold",
        "createdieselgenerators:chemical_sprayer", "createdieselgenerators:chemical_sprayer_lighter", "createdieselgenerators:chemical_turret",
        "createdieselgenerators:lighter", "createdieselgenerators:entity_filter"],
      recipe("createdieselgenerators:crafting/oil_scanner", "createdieselgenerators:crafting/distillation_controller")
      + [{"type": "look"}],
      ("Нефть", "Чёрная вода из-под земли горит лучше угля. Сканер найдёт её, качалка поднимет, а колонна разделит на бензин и дизель.",
       "Под равниной что-то чёрное и жидкое."),
      ("Oil", "The black water under the ground burns better than coal. A scanner finds it, a pumpjack lifts it, a tower splits it into petrol and diesel.",
       "There is something black and liquid under the plain."),
      exclude=["createdieselgenerators:*_cement_bucket"])
    k("diesel_engines", S, ["createdieselgenerators:diesel_engine", "createdieselgenerators:large_diesel_engine", "createdieselgenerators:huge_diesel_engine",
        "createdieselgenerators:engine_silencer", "createdieselgenerators:engine_turbocharger", "createdieselgenerators:burner",
        "create_smart_diesel_generator:*"],
      recipe("createdieselgenerators:crafting/diesel_engine")
      + [{"type": "look"}],
      ("Дизельный двигатель", "Сила как у паровоза, а места нужно втрое меньше. Топливо горит прямо в цилиндрах.",
       "Пар силён, но котёл огромный."),
      ("Diesel Engine", "The strength of a steam engine in a third of the space. The fuel burns right in the cylinders.",
       "Steam is strong, but the boiler is huge."))
    k("electricity", S, ["createaddition:alternator", "createaddition:electric_motor", "createaddition:connector", "createaddition:large_connector",
        "createaddition:small_light_connector", "createaddition:modular_accumulator", "createaddition:tesla_coil",
        "createaddition:portable_energy_interface", "createaddition:digital_adapter", "createaddition:redstone_relay",
        "createaddition:electric_pump", "createaddition:servo_motor", "createaddition:electrum_amulet", "createaddition:barbed_wire"],
      recipe("createaddition:mechanical_crafting/alternator", "createaddition:mechanical_crafting/electric_motor")
      + [{"type": "look"}],
      ("Электричество", "Генератор превращает вращение в ток, провода несут его далеко, мотор — обратно во вращение.",
       "Вращение не протянешь через всю базу. А если в провод?"),
      ("Electricity", "An alternator turns rotation into current, wires carry it far, a motor turns it back into rotation.",
       "You cannot run rotation across the whole base. What about through a wire?"))
    k("biofuel", S, ["createaddition:biomass", "createaddition:biomass_pellet", "createaddition:biomass_pellet_block", "createaddition:bioethanol_bucket",
        "createaddition:seed_oil_bucket", "createaddition:cake_base", "createaddition:cake_base_baked", "createaddition:chocolate_cake",
        "createaddition:honey_cake", "createaddition:straw"],
      take("createaddition:biomass", "createaddition:seed_oil_bucket", "createaddition:bioethanol_bucket"),
      ("Биотопливо", "Масло из семян, спирт, биомасса. Топливо теперь растёт на грядке, и поле кормит ещё и моторы.",
       "Топливо кончится. Его можно вырастить?"),
      ("Biofuel", "Seed oil, spirit, biomass. Fuel now grows in a garden bed, and the field feeds the engines as well.",
       "Fuel runs out. Can you grow it?"))
    # ===== снаряжение =====
    k("sa_gear", S, ["create_sa:*_exoskeleton_chestplate", "create_sa:*_jetpack_chestplate", "create_sa:curios_jetpack", "create_sa:brass_pickaxe",
        "create_sa:brass_axe", "create_sa:brass_shovel", "create_sa:brass_hoe", "create_sa:brass_sword", "create_sa:brass_helmet",
        "create_sa:brass_chestplate", "create_sa:brass_leggings", "create_sa:brass_boots", "create_sa:blazing_*", "create_sa:experience_*"],
      recipe("create_sa:andesite_exoskeleton_recipe", "create_sa:andesite_jetpack_recipe", "create_sa:copper_propeler_recipe",
             "create_sa:brass_jetpack_recipe")
      + [{"type": "look_player"}],
      ("Экзоскелет и ранец", "Рама на плечах бьёт сильнее тебя, ранец поднимает над землёй. Чем лучше металл, тем дольше земля остаётся внизу.",
       "Паровая машина поместилась бы за спиной."),
      ("Exoskeleton and Jetpack", "A frame on your shoulders hits harder than you do, a jetpack lifts you off the ground. The better the metal, the longer you stay up.",
       "A steam engine could fit on your back."),
      exclude=["create_sa:netherite_*"])
    k("sa_machines", S, ["create_sa:brass_drone_item", "create_sa:drone_controller", "create_sa:portable_drill", "create_sa:block_picker", "create_sa:flamethrower",
        "create_sa:grapplin_whisk", "create_sa:copper_magnet", "create_sa:small_*", "create_sa:medium_*", "create_sa:large_*"],
      recipe("create_sa:brass_drone_recipe", "create_sa:portable_drill_recipe", "create_sa:flamethrower_recipe", "create_sa:grapplin_whisk_recipe")
      + [{"type": "look_player"}],
      ("Механика в дорогу", "Дрон, ручной бур, огнемёт, крюк из венчика. То, что стояло в мастерской, теперь помещается в руках.",
       "Машина хороша, только с места не сдвинется. А если сделать её поменьше?"),
      ("Machines to Go", "A drone, a hand drill, a flamethrower, a hook made from a whisk. What used to fill the workshop now fits in your hands.",
       "The machine is good, but it will not budge. What if you made it smaller?"))
    # Create: Octo Arms 2.0 (мод tentaworks; задача 20, Батыр скачал руками 16.12): ранец со щупальцами — стадия 4 (заметка 13)
    k("octo_rig", S, ["sophisticatedairtank:*", "tentaworks:copper_tentacle_rig", "tentaworks:netherite_tentacle_rig", "tentaworks:*_placeable"],
      recipe("tentaworks:mechanical_crafting/copper_tentacle_rig", "tentaworks:mechanical_crafting/fitted_copper_tentacle_rig")
      + [{"type": "look_player"}],
      ("Щупальцевый ранец", "Четыре щупальца за спиной, и стена становится дорогой, потолок тоже. Дай им манипуляторы, и они будут копать и строить.",
       "Баллон с воздухом, а к нему — руки, которых у людей нет."),
      ("Tentacle Rig", "Four tentacles on your back, and a wall becomes a road, the ceiling too. Give them deployers and they will dig and build.",
       "An air tank, and on it, arms that people do not have."))
    k("radar", S, ["create_radar:*"],
      recipe("create_radar:crafting/radar_bearing", "create_radar:crafting/monitor")
      + [{"type": "look"}],
      ("Радар", "Тарелка видит корабли и мобов далеко вокруг, контроллер огня наводит пушки.", "Враг приходит из-за горизонта."),
      ("Radar", "A dish sees ships and mobs far around, a fire controller aims the guns.", "The enemy comes from beyond the horizon."),
      exclude=["create_radar:creative_*"])
    # ===== пушки =====
    k("cannon_basics", S, ["createbigcannons:cannon_mount", "createbigcannons:fixed_cannon_mount", "createbigcannons:cannon_mount_extension",
                           "createbigcannons:yaw_controller", "createbigcannons:cannon_loader", "createbigcannons:ram_*",
                           "createbigcannons:worm*", "createbigcannons:cannon_carriage", "createbigcannons:pair_of_cannon_wheels",
                           "createbigcannons:log_cannon_*", "createbigcannons:wrought_iron_*", "createbigcannons:cast_iron_*",
                           "createbigcannons:bronze_*", "createbigcannons:powder_charge", "createbigcannons:empty_powder_charge",
                           "createbigcannons:packed_gunpowder", "createbigcannons:gunpowder_pinch", "createbigcannons:solid_shot",
                           "createbigcannons:shot_balls", "createbigcannons:bag_of_grapeshot", "createbigcannons:mortar_stone*",
                           "createbigcannons:*_fuze", "createbigcannons:traffic_cone", "createbigcannons:gas_mask"],
      take("createbigcannons:cast_iron_ingot")
      + [{"type": "look"}],
      ("Большие пушки", "Ствол, казённик, лафет и заряд. Теперь крепкая стена защищает только от тех, у кого пушки нет.",
       "Железо с углём под прессом — чугун. Что из него отлить?"),
      ("Big Cannons", "A barrel, a breech, a mount and a charge. From now on a strong wall only stops those who have no cannon.",
       "Iron pressed with coal is cast iron. What could you cast from it?"),
      exclude=["createbigcannons:*autocannon*"])
    k("cannon_foundry", S, ["createbigcannons:*_cast_mould", "createbigcannons:basin_foundry_lid", "createbigcannons:casting_sand",
                            "createbigcannons:molten_*", "createbigcannons:cannon_builder", "createbigcannons:cannon_drill",
                            "createbigcannons:cannon_welder", "createbigcannons:unbored_*", "createbigcannons:steel_*",
                            "createbigcannons:built_up_steel_*", "createbigcannons:thick_steel_*", "createbigcannons:*_steel_*",
                            "createbigcannons:block_armor_inspection_tool", "createbigcannons:cannon_crafting_wand"],
      recipe("createbigcannons:cannon_drill", "createbigcannons:cannon_builder")
      + [{"type": "look"}],
      ("Литейная", "Формы, расплавленный металл, сверло и сварка: стволы из чугуна и стали любой длины.",
       "Ствол из блоков слабый. А если отлить целиком?"),
      ("Foundry", "Moulds, molten metal, a drill and a welder: barrels of cast iron and steel of any length.",
       "A barrel of blocks is weak. What if you cast it whole?"),
      exclude=["createbigcannons:*nethersteel*", "createbigcannons:*autocannon*"])
    k("cannon_shells", S, ["createbigcannons:*_shell", "createbigcannons:ap_shot", "createbigcannons:big_cartridge*", "createbigcannons:tracer_tip"],
      recipe("createbigcannons:he_shell", "createbigcannons:ap_shell")
      + [{"type": "look_player"}],
      ("Снаряды", "Один рвёт стену, другой её протыкает, третий прячет тебя в дыму. Снаряд выбирают до боя.",
       "Ядро просто бьёт. А если оно взорвётся?"),
      ("Shells", "One bursts a wall, another pierces it, a third hides you in smoke. A shell is chosen before the fight.",
       "A shot just hits. What if it explodes?"))
    k("autocannons", S, ["createbigcannons:*autocannon*", "createbigcannons:*machine_gun*", "createbigcannons:quickfiring_mechanism",
                         "createbigcannons:recoil_spring", "createbigcannons:partial_recoil_spring", "createbigcannons:spring_wire",
                         "createbigcannons:partial_*_breech_extractor"],
      recipe("createbigcannons:autocannon_ammo_container", "createbigcannons:flak_autocannon_round",
             "createbigcannons:cutting/autocannon_cartridge_sheet_brass")
      + [{"type": "look_player"}],
      ("Автопушка", "Пружина отката и обойма: очередь вместо одного выстрела.", "Большая пушка перезаряжается долго."),
      ("Autocannon", "A recoil spring and a magazine: a burst instead of a single shot.", "The big cannon reloads slowly."),
      exclude=["createbigcannons:creative_*", "createbigcannons:*nethersteel*"])
    k("cbc_advanced", S, ["cbc_at:*", "cbcatfix:*", "cbc_cryo_cannon:*"],
      recipe("cbcatfix:mechanical_crafting/rockets/ap_rocket_item_lightweight", "cbc_cryo_cannon:cryo_chamber")
      + [{"type": "look_player"}],
      ("Пушки нового поколения", "Ракеты летят стаей, снаряд тоньше и злее, ствол почти не дёргает. А криопушка бьёт тем, чего зараза боится, холодом.",
       "Снаряд летит медленно, и враг успевает уйти."),
      ("Next Generation Cannons", "Rockets fly in packs, shells are thinner and meaner, the barrel hardly kicks. And a cryo cannon fires what the infection fears: cold.",
       "The shell flies slowly, and the enemy gets away."),
      exclude=["cbc_at:*nethersteel*", "cbc_at:creative_*", "cbcatfix:small_rocket_propellant"])
    # ===== связь, деньги, машины =====
    k("computers", S, ["computercraft:*", "ccsconnector:*"],
      recipe("computercraft:computer_advanced")
      + [{"type": "look"}],
      ("Компьютеры", "Компьютер, монитор, модем и черепашка-робот: программа управляет заводом.", "Сигналов стало слишком много. Кто их считает?"),
      ("Computers", "A computer, a monitor, a modem and a turtle robot: a program runs the factory.", "There are too many signals now. Who counts them?"),
      exclude=["computercraft:computer_command", "computercraft:*creative*"])
    k("numismatics", S, ["numismatics:*"],
      recipe("numismatics:crafting/vendor", "numismatics:crafting/bank_terminal")
      + [{"type": "look"}],
      ("Своя лавка и банк", "Автомат торгует, банкомат хранит, карта помнит счёт. Монеты работают, пока ты спишь.",
       "Чтобы продать одну вещь, приходится весь день стоять рядом."),
      ("Your Own Shop and Bank", "The vendor sells, the bank terminal keeps, the card remembers the balance. Your coins work while you sleep.",
       "To sell a single thing you have to stand beside it all day."),
      exclude=("numismatics:creative_*", "numismatics:spur", "numismatics:bevel", "numismatics:sprocket", "numismatics:cog",
               "numismatics:crown", "numismatics:sun"))
    k("radios", S, ["simpleradio:radio", "simpleradio:transceiver", "simpleradio:walkie_talkie", "simpleradio:spuddie_talkie", "simpleradio:receiver",
        "simpleradio:transmitter", "simpleradio:speaker", "simpleradio:microphone", "simpleradio:frequencer", "simpleradio:radiosmither"],
      recipe("simpleradio:radio", "simpleradio:transceiver")
      + [{"type": "look"}, {"type": "look_player"}],
      ("Рация", "Голос по радио: рация в руке, приёмник с динамиком на базе.", "Друг далеко, а кричать бесполезно."),
      ("Radio", "Voice over radio: a walkie-talkie in hand, a receiver with a speaker at the base.", "Your friend is far away and shouting is useless."))
    k("mob_spawners", S, ["create_mob_spawners:*"], BLOCK,
      ("Механический спавнер", "Ловушка для душ и машина, которая выращивает мобов из жидкой души.",
       "Мобов мало, а кости нужны."),
      ("Mechanical Spawner", "A soul catcher and a machine that grows mobs from liquid soul.", "There are few mobs, and you need bones."))
    # ===== импланты (Chromeware) =====
    k("cyber_surgery", S, ["chromeware:surgery_chair", "chromeware:augment_table", "chromeware:body_pod", "chromeware:empty_syringe",
                           "chromeware:blood_syringe", "chromeware:*immunosuppressant*", "chromeware:neofiber", "chromeware:chitin",
                           "chromeware:mechatronic_core", "chromeware:bioconductor", "chromeware:severed_limb", "chromeware:body",
                           "chromeware:lullaby", "chromeware:lullaby_bucket", "chromeware:*build_schematic*"],
      recipe("chromeware:surgery_chair", "chromeware:augment_table")
      + [{"type": "look"}],
      ("Кушетка имплантов", "Кушетка рипердока и подавители отторжения: тело принимает металл.",
       "Кресло, лампа, тонкие лезвия. Кому-то здесь уже меняли глаза."),
      ("Implant Chair", "A ripperdoc's chair and rejection suppressants: the body accepts metal.",
       "A chair, a lamp, thin blades. Someone has had their eyes changed here."),
      entities=["chromeware:surgery_seat"])
    k("cyber_optics", S, ["chromeware:kiroshi_*", "chromeware:clairvoyant", "chromeware:deep_field_visual_interface",
                          "chromeware:visual_cortex_support", "chromeware:trajectory_analysis", "chromeware:threat_evac",
                          "chromeware:atomic_sensors", "chromeware:biomonitor"],
      recipe("chromeware:kiroshi_zoom")
      + [{"type": "look_player"}],
      ("Оптика", "Глаза Kiroshi приближают, подсвечивают врагов и видят сквозь дым. Иногда кажется, что через них смотришь не только ты.",
       "Глаз видит не всё. А если заменить его?"),
      ("Optics", "Kiroshi eyes zoom, highlight enemies and see through smoke. Sometimes it feels as if you are not the only one looking through them.",
       "The eye does not see everything. What if you replace it?"))
    k("cyber_limbs", S, ["chromeware:cyber_*", "chromeware:mantis_*", "chromeware:gorilla_*", "chromeware:lynx_*", "chromeware:monowire*",
                         "chromeware:projectile_launch_system", "chromeware:pls_shotgun", "chromeware:chest_machine_gun",
                         "chromeware:fortified_ankles", "chromeware:ankles_long_jump", "chromeware:spring_joints", "chromeware:jenkins_*",
                         "chromeware:reinforced_tendons", "chromeware:titanium_bones", "chromeware:dense_marrow", "chromeware:bionic_joints",
                         "chromeware:subdermal_armor", "chromeware:carapace*", "chromeware:epimorphic_skeleton", "chromeware:kinetic_frame",
                         "chromeware:handle_wrap", "chromeware:built_in_cooker", "chromeware:nano_plating"],
      recipe("chromeware:kinetic_frame", "chromeware:cyber_arm", "chromeware:cyber_leg", "chromeware:epimorphic_skeleton", "chromeware:gorilla_arms",
             "chromeware:mantis_blades")
      + [{"type": "look_player"}],
      ("Кибер-руки и ноги", "Клинки в предплечьях, кулаки, которые ломают двери, ноги, которым хватает одного прыжка. Старые руки забудутся быстро.",
       "Рука устаёт и ломается. А железная?"),
      ("Cyber Limbs", "Blades in the forearms, fists that break doors, legs that need only one leap. The old hands are soon forgotten.",
       "An arm tires and breaks. What about an iron one?"))
    k("cyber_organs", S, ["chromeware:second_heart", "chromeware:blood_pump", "chromeware:immuno_pump", "chromeware:adrenaline_*",
                          "chromeware:adreno_trigger", "chromeware:tyrosine_injector", "chromeware:feen_x", "chromeware:microgenerator",
                          "chromeware:heatsink", "chromeware:shock_absorber", "chromeware:shock_n_awe", "chromeware:pain_editor",
                          "chromeware:painducer", "chromeware:heal_on_kill", "chromeware:scar_coalescer", "chromeware:tendons_extra_reserve",
                          "chromeware:leeroy_ligament_system", "chromeware:clutch_padding", "chromeware:isometric_stabilizer",
                          "chromeware:universal_booster", "chromeware:cox_2_cybersomatic_optimizer", "chromeware:electromag_recycler",
                          "chromeware:cogito_lattice", "chromeware:memory_boost", "chromeware:limiter", "chromeware:countershell",
                          "chromeware:proxishield", "chromeware:revulsor", "chromeware:reflex_tuner", "chromeware:newton_module",
                          "chromeware:quantum_tuner", "chromeware:peripheral_inverse", "chromeware:identity_scrambler",
                          "chromeware:immovable_force", "chromeware:optical_camo", "chromeware:amplifier", "chromeware:microrotors",
                          "chromeware:chrome_compressor", "chromeware:feedback_circuit", "chromeware:stabber", "chromeware:sentry",
                          "chromeware:stalker", "chromeware:scarab", "chromeware:axolotl", "chromeware:cockatrice", "chromeware:the_oracle",
                          "chromeware:black_mamba", "chromeware:*_mamba", "chromeware:doomsayer", "chromeware:rara_avis",
                          "chromeware:para_bellum", "chromeware:time_clock", "chromeware:self_ice", "chromeware:capri_relic",
                          "chromeware:relic_together_forever", "chromeware:cellular_adapter",
                          "chromeware:behavioral_imprint_synced_faceplate"],
      recipe("chromeware:amplifier", "chromeware:heatsink", "chromeware:microgenerator", "chromeware:tendons_extra_reserve",
             "chromeware:cox_2_cybersomatic_optimizer", "chromeware:identity_scrambler")
      + [{"type": "look_player"}],
      ("Кибер-органы", "Второе сердце подхватит, если встанет первое. Тело работает лучше, чем было задумано.",
       "Сердце бьётся одно. А если их будет два?"),
      ("Cyber Organs", "A second heart takes over if the first one stops. The body works better than it was designed to.",
       "There is one heart beating. What if there were two?"))
    k("sandevistan", S, ["chromeware:sandevistan*", "chromeware:berserk*", "chromeware:zetatech_berserk", "chromeware:overclock",
                          "chromeware:kerenzikov*", "chromeware:defenzikov"],
      recipe("chromeware:berserk_biodyne", "chromeware:sandevistan_warp_dancer", "chromeware:sandevistan_zetatech", "chromeware:berserk_adrenaline",
             "chromeware:berserk_open_arms", "chromeware:overclock")
      + [{"type": "look_player"}],
      ("Сандевистан и Берсерк", "Время замедляется, тело не чувствует боли. Цена — перегрев и рассудок.",
       "Мир слишком быстрый. А если ускорить себя?"),
      ("Sandevistan and Berserk", "Time slows, the body feels no pain. The price is overheating and your sanity.",
       "The world is too fast. What if you sped yourself up?"),
      exclude=("chromeware:sandevistan_apogee",))
    k("cyberdecks", S, ["chromeware:cyberdeck*", "chromeware:ram_*", "chromeware:camillo_ram_manager", "chromeware:os_*", "chromeware:ex_disk", "chromeware:ice_*",
        "chromeware:quickhack_*"],
      recipe("chromeware:cyberdeck", "chromeware:cyberdeck_arasaka", "chromeware:cyberdeck_biotech", "chromeware:cyberdeck_microcyber")
      + [{"type": "look_player"}],
      ("Кибердека и взломы", "Дека в голове, и чужой имплант слушается щелчка пальцев: перегрев, короткое замыкание, осечка. Память у неё не бесконечная.",
       "У врага тоже импланты. Их можно взломать?"),
      ("Cyberdeck and Quickhacks", "A deck in your head, and someone else's implant obeys a snap of your fingers: overheat, short circuit, misfire. Its memory has limits.",
       "The enemy has implants too. Can they be hacked?"),
      exclude=["chromeware:quickhack_*_t5", "chromeware:quickhack_blackwall_gateway", "chromeware:quickhack_system_collapse", "chromeware:quickhack_suicide", "chromeware:quickhack_cyberpsychosis"])
    # ===== заражение (Spore) =====
    k("infection", S, ["spore:remains", "spore:wall_remains", "spore:rotten_scraps", "spore:mutated_fiber", "spore:decayed_limbs",
                       "spore:decayed_torso", "spore:cooked_torso"], MOB,
      ("Заражение", "Грибница забирает людей и зверей, и они встают снова, уже не собой. Они не злятся. Они зовут к себе.",
       "Человек вдалеке идёт неровно, будто его ведут."),
      ("Infection", "The mycelium takes people and beasts, and they rise again, no longer themselves. They are not angry. They are calling you in.",
       "A person in the distance walks unevenly, as if being led."),
      entities=[f"spore:{e}" for e in SPORE_MOBS])
    k("evolved", S, ["spore:claw", "spore:claw_fragment", "spore:fang", "spore:spine", "spore:spine_fragment", "spore:tendons",
                     "spore:ligaments", "spore:membrane_block", "spore:wing_membrane", "spore:fins", "spore:armor_fragment",
                     "spore:shield_fragment", "spore:sickle_fragment", "spore:hand", "spore:vocals", "spore:nerves", "spore:lungs",
                     "spore:innards", "spore:cerebrum", "spore:brain_remnants", "spore:altered_spleen", "spore:hyperbolized_liver",
                     "spore:mutated_heart", "spore:amalgamated_heart", "spore:fleshy_*", "spore:plated_muscle", "spore:organite",
                     "spore:*_sack", "spore:*_gland", "spore:*_lump", "spore:tumor", "spore:*_tumor", "spore:vigil_eye"], MOB,
      ("Развитые формы", "Заражённые срастаются и меняются: когти, иглы, панцири, кислота. Из их тел — материал.",
       "Этот заражённый больше похож на зверя, чем на человека."),
      ("Evolved Forms", "The infected fuse and change: claws, spines, shells, acid. Their bodies are material.",
       "This infected one looks more like a beast than a person."),
      entities=[f"spore:{e}" for e in SPORE_EVOLVED])
    k("hiveminds", S, ["spore:living_core", "spore:corrupted_record", "spore:forgotten_record", "spore:forsaken_record"], MOB,
      ("Разум роя", "Заражённых ведут огромные твари: Прото-разум, Гинденбург, Гаубица, Осадный. Убей голову, и тело распадётся.",
       "Заражённые идут вместе, будто ими кто-то командует."),
      ("The Hivemind", "Huge creatures lead the infected: Proto-Hivemind, Hindenburg, Howitzer, Sieger. Kill the head and the body falls apart.",
       "The infected move together, as if someone commands them."),
      entities=[f"spore:{e}" for e in SPORE_GIANTS])
    k("spore_lab", S, ["spore:syringe", "spore:*_syringe", "spore:syringe_gun", "spore:*_reagent", "spore:*_agent", "spore:*_vial", "spore:incubator",
        "spore:surgery_table", "spore:scanner", "spore:cdu", "spore:pci", "spore:compound", "spore:ice_canister", "spore:documents",
        "spore:circuit_board", "spore:gas_mask", "spore:respirator", "spore:fungal_bonemeal", "spore:zoaholic", "spore:bucket_of_bile"],
      recipe("spore:surgery_table", "spore:cdu")
      + take("spore:documents", "spore:circuit_board")
      + [{"type": "look"}],
      ("Лаборатория заражения", "Шприцы, реагенты, инкубатор и сканер: изучить заразу, чтобы бить её её же оружием.",
       "Кто-то уже изучал заразу: остались записи и пробирки."),
      ("Infection Lab", "Syringes, reagents, an incubator and a scanner: study the infection to fight it with its own weapons.",
       "Someone has studied the infection before: notes and vials are left."))
    k("spore_weapons", S, ["spore:cleaver", "spore:greatsword", "spore:saber", "spore:rapier", "spore:scythe", "spore:sickle",
                           "spore:halberd", "spore:maul", "spore:mace", "spore:knife", "spore:spike", "spore:boomerang", "spore:reaver",
                           "spore:terroriser", "spore:armads", "spore:mistmaker", "spore:bile_blaster", "spore:infected_*",
                           "spore:combat_*", "spore:shield", "spore:r_elytron", "spore:r_wing"], CRAFT,
      ("Оружие из плоти", "Клинки из костей и когтей заражённых: они растут и чинятся сами.", "Кость заражённого острее стали."),
      ("Flesh Weapons", "Blades of the infected's bones and claws: they grow and mend themselves.", "An infected bone is sharper than steel."))
    k("spore_armor", S, ["spore:inf_*", "spore:plated_*", "spore:living_*", "spore:flesh_horse_armor", "spore:armor_plate",
                         "spore:compound_plate"],
      recipe("create:compacting/armor_plate", "spore:armor_plate_recipe_surgery")
      + [{"type": "look_player"}],
      ("Живая броня", "Пластины и панцири заражённых: броня, которая срастается после удара.", "Панцирь развитого не пробила даже стрела."),
      ("Living Armor", "Plates and shells of the infected: armor that knits together after a blow.", "Not even an arrow pierced the evolved one's shell."),
      exclude=("spore:living_core",))
    k("inquisition", S, ["sporeinquisition:*"],
      recipe("inqui:ice_bomb")
      + [{"type": "pickup"}],
      ("Инквизиция", "Так экипаж звал свой карантин: там допрашивали каждого, кто шёл из третьего трюма. Людей не осталось. Остались записки, оружие и холод.",
       "На снегу заражённому явно хуже. А если принести холод с собой?"),
      ("The Inquisition", "That was the crew's name for their own quarantine: it questioned everyone who came from hold three. The people are gone. Notes, weapons and cold remain.",
       "The infected fare badly on snow. What if you bring the cold along?"))
    # ===== ОРИОН и Жива =====
    k("orion_machines", S, ["vivacore:armor_plate", "vivacore:armor_plate_infected", "vivacore:combat_chip", "vivacore:servo",
                            "vivacore:servo_infected", "vivacore:power_actuator", "vivacore:turbine_module", "vivacore:optical_sensor",
                            "vivacore:nanite_suspension"], MOB,
      ("Машины ОРИОНа", "Дроны, пехота, снайперы, танки, вертолёты. Программа ещё работает и считает тебя чужим. Детали сбитых машин береги: из них собирают импланты, а чипы и сервоприводы нужны для большой стройки.",
       "Над лесом жужжит дрон. На нём тот же знак, что на обломках."),
      ("ORION Machines", "Drones, infantry, snipers, tanks, helicopters. The program is still running, and it counts you as an outsider. Save the parts of fallen machines: implants are made from them, and the great build needs chips and servos.",
       "A drone hums over the forest. It bears the same sign as the wreckage."),
      entities=["vivacore:scout_drone", "vivacore:infantry_light", "vivacore:infantry_heavy", "vivacore:sniper", "vivacore:tank",
                "vivacore:helicopter", "vivacore:mech_walker", "vivacore:swarm_unit", "vivacore:core_guardian"],
      # армия по умолчанию выключена (army.enabled = false) — машин может не быть вовсе; стены лаборатории есть всегда
      blocks=["vivacore:orion_wall", "vivacore:orion_wall_hazard", "vivacore:orion_floor"])
    # латунный ключ — без знания: дверь ОРИОНа не должна зависеть от изученного (стадия ключа — по рецепту, 4)
    # устройство Живы — тоже без знания: сюжет не должен упираться в изученное (стадия — по рецепту из латуни, 4)

    # ===== задача 19: новые моды стадии 4 =====
    # --- Alex's Caves: токсичные пещеры и Тремордзилла ---
    AC = "alexscaves:"
    k("ac_toxic", S, ["alexscaves:radrock", "alexscaves:acidic_radrock", "alexscaves:*uranium*", "alexscaves:acid_bucket", "alexscaves:hazmat_mask",
        "alexscaves:hazmat_chestplate", "alexscaves:hazmat_leggings", "alexscaves:hazmat_boots", "alexscaves:nuclear_*", "alexscaves:fissile_core",
        "alexscaves:radon_bottle", "alexscaves:radgill", "alexscaves:cooked_radgill", "alexscaves:radgill_bucket", "alexscaves:toxic_paste",
        "alexscaves:sulfur", "alexscaves:sulfur_dust", "alexscaves:unrefined_waste", "alexscaves:waste_drum", "alexscaves:green_soylent",
        "alexscaves:remote_detonator", "alexscaves:raygun", "alexscaves:polymer_plate", "alexscaves:charred_remnant", "alexscaves:spelunkie",
        "alexscaves:enigmatic_engine"],
      take("alexscaves:uranium_shard", "alexscaves:sulfur", "alexscaves:radgill", "alexscaves:toxic_paste")
      + [{"type": "look"}],
      ("Токсичные пещеры", "Зелёный свет, кислотные озёра, уран. Без защитного костюма сюда приходят один раз.",
       "Под землёй светится зелёным, и в горле першит."),
      ("Toxic Caves", "Green light, acid lakes, uranium. Without a hazmat suit you come here only once.",
       "Underground something glows green, and your throat itches."),
      entities=[AC + "nucleeper", AC + "radgill", AC + "brainiac", AC + "gammaroach", AC + "raycat", AC + "nuclear_bomb"])
    k("ac_tremorzilla", S, [AC + "tremorzilla_egg"], MOB,
      ("Тремордзилла", "Атомный ящер. Его дыхание плавит камень. Говорят, его можно приручить. Кто говорит, неизвестно.",
       "В токсичных пещерах лежит огромное яйцо, и оно тёплое."),
      ("Tremorzilla", "An atomic lizard. Its breath melts stone. They say it can be tamed. Who says so is not known.",
       "A huge egg lies in the toxic caves, and it is warm."),
      entities=[AC + "tremorzilla"])
    # --- Create: Gunsmithing: оружие из мастерской Create ---
    CG = "cgs:"
    k("cgs_metals", S, ["cgs:lead_ingot", "cgs:lead_nugget", "cgs:lead_block", "cgs:lead_ore", "cgs:deepslate_lead_ore", "cgs:raw_lead", "cgs:raw_lead_block",
        "cgs:lead_balls", "cgs:steel_ingot", "cgs:steel_nugget", "cgs:steel_block", "cgs:steel_sheet", "cgs:niter", "cgs:sulfur", "cgs:sulfur_ore",
        "cgs:guano", "cgs:charcoal_dust"],
      take("cgs:raw_lead", "cgs:lead_ingot", "cgs:steel_ingot", "cgs:niter", "cgs:sulfur"),
      ("Свинец, сталь и селитра", "Из свинца льют пули, из стали — стволы, из селитры и серы делают порох.", "Чем зарядить ружьё, если пороха мало?"),
      ("Lead, Steel and Niter", "Lead makes bullets, steel makes barrels, niter and sulfur make powder.", "What to load a gun with when powder runs short?"))
    k("cgs_guns", S, ["cgs:revolver", "cgs:shotgun*", "cgs:gatling*", "cgs:flintlock*", "cgs:nailgun*", "cgs:launcher*", "cgs:blazegun", "cgs:ballistazooka",
        "cgs:scope", "cgs:blunderbuss_*", "cgs:auto_fire", "cgs:big_bayonet", "cgs:spear", "cgs:round_*", "cgs:shell_*", "cgs:paper_cartridge",
        "cgs:paper_shot", "cgs:press_form_*"],
      recipe("cgs:mechanical_crafting/revolver", "cgs:mechanical_crafting/shotgun", "cgs:mechanical_crafting/nailgun", "cgs:mechanical_crafting/gatling")
      + [{"type": "look_player"}],
      ("Оружейная мастерская", "Револьвер, дробовик, пулемёт и даже гвоздомёт собираются из деталей, как любая машина. Патроны к ним штампует пресс.",
       "Механизмы крутятся сами. А могут они стрелять?"),
      ("Gunsmith's Workshop", "A revolver, a shotgun, a gatling gun, even a nailgun: all built from parts like any machine. A press stamps the rounds.",
       "Machines turn by themselves. Can they shoot?"))
    k("cgs_explosives", S, ["cgs:frag_grenade", "cgs:rocket*", "cgs:tank_*", "cmpackagepipebomb:pipebomb"],
      recipe("cgs:frag_grenade")
      + [{"type": "look_player"}],
      ("Гранаты и ракеты", "Осколочная граната и ракеты для ракетницы. Не бросай под ноги.", "Если порох запереть в железо и бросить?"),
      ("Grenades and Rockets", "A frag grenade and rockets for the launcher. Do not throw it at your feet.", "What if powder is locked in iron and thrown?"))
    # --- Viva Core: средний и большой щит (задача 19) ---
    k("viva_shield_heavy", S, ["vivacore:shield_medium", "vivacore:shield_large"],
      BLOCK,
      ("Большие щиты", "Поле шире дома, а потом и шире всей базы. За это щит просит больше вращения: следи, чтобы валы не встали.",
       "Малый щит уже не накрывает весь дом."),
      ("Large Shields", "The field grows wider than the house, then wider than the whole base. In return it asks for more rotation: do not let the shafts stop.",
       "The small shield no longer covers the whole house."))
    # задача 22, п. 5: снаряды Dragonworks — по рецепту стадия 4 (латунь, пушки CBC)
    k("dragonworks_shells", S, ["dragonworks:*fang_round", "dragonworks:*fang_shell", "dragonworks:incomplete_*"], CRAFT,
      ("Драконьи снаряды", "Пули и снаряды с драконьей кровью и чешуёй: огонь, лёд и молния летят туда, куда ты целишься.",
       "Кровь дракона обжигает даже в склянке. А если зарядить её в ствол?"),
      ("Dragon Shells", "Rounds and shells with dragon blood and scales: fire, ice and lightning fly where you aim.",
       "Dragon blood burns even in a flask. What if you load it into a barrel?"))
    # ===== задача 22, продолжение, п. A: ракету ОРИОНа сбивает только перехватчик. Стадия 4 — как автопушки и радары (19.12) =====
    k("interceptor", S, ["vivacore:interceptor_round"], CRAFT,
      ("Перехватчик", "Чует чужую ракету и рвётся рядом. Сбитая не взрывается, а втыкается в землю: не подавай на неё сигнал.",
       "Ракета летит быстрее стрелы. Чем её достать?"),
      ("Interceptor", "It senses an enemy missile and bursts beside it. A downed missile does not explode, it sticks in the ground: give it no signal.",
       "A missile flies faster than an arrow. What can reach it?"))
