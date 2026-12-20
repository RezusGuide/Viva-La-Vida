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


def build(b, S):
    k = b.k
    # ===== латунь =====
    k("brass", S, ["create:brass_ingot", "create:brass_nugget", "create:brass_sheet", "create:brass_block", "create:brass_bars",
                   "create:brass_ladder", "create:brass_scaffolding", "create:brass_door", "create:brass_table_cloth", "create:brass_casing",
                   "create:brass_encased_*", "createcasing:*brass*", "createdeco:*brass*", "dndecor:*brass*", "createmoregirder:brass_*",
                   "bellsandwhistles:brass_*", "bits_n_bobs:brass_*", "suppsquared:brass_lantern", "create:brass_hand"], ANY,
      ("Латунь", "Медь и цинк, сплавленные жаром горелки всполоха. Из латуни — всё точное: механизмы, трубы, датчики.",
       "Медь и цинк в чаше. Но обычного огня мало."),
      ("Brass", "Copper and zinc fused by the heat of a blaze burner. Everything precise is made of brass: mechanisms, tubes, sensors.",
       "Copper and zinc in a basin. But ordinary fire is not enough."))
    k("blaze_burner", S, ["create:blaze_burner", "create:empty_blaze_burner", "create:blaze_cake", "create:blaze_cake_base"], ANY,
      ("Горелка всполоха", "Пойманный всполох греет чашу. Покорми его тортом, и пламя станет синим и жарче.",
       "Огненный стержень ещё тёплый. А если поймать живого?"),
      ("Blaze Burner", "A captured blaze heats the basin. Feed it cake, and the flame turns blue and hotter.",
       "The blaze rod is still warm. What if you catch a living one?"))
    k("steam_engine", S, ["create:steam_engine", "create:steam_whistle", "create:flywheel", "dndecor:*_flywheel",
                          "bits_n_bobs:flywheel_bearing"], BLOCK,
      ("Паровой двигатель", "Бак над горелкой кипит, пар толкает поршень — силы как у десятка колёс.",
       "Вода над огнём кипит и рвётся наружу. Куда девать эту силу?"),
      ("Steam Engine", "A tank over a burner boils, steam pushes the piston — the power of a dozen wheels.",
       "Water over fire boils and wants out. Where can that force go?"))
    k("precision_parts", S, ["create:precision_mechanism", "create:electron_tube"], CRAFT,
      ("Точная механика", "Механизм из латуни и шестерёнок и электронная лампа: без них не собрать ничего сложного.",
       "Латуни много. Что из неё собрать тонкое?"),
      ("Precision Parts", "A mechanism of brass and cogs, and an electron tube: nothing complex can be built without them.",
       "Plenty of brass. What fine thing can you build from it?"))
    k("brass_logistics", S, ["create:brass_funnel", "create:brass_tunnel", "create:smart_chute", "create:smart_fluid_pipe",
                             "create:content_observer", "create:stockpile_switch", "create:filter", "create:attribute_filter",
                             "create:factory_gauge", "create:display_link", "create:display_board", "create:nixie_tube", "create:placard",
                             "dndecor:*_display_board", "createdeco:*_placard", "create_connected:brass_chute",
                             "create_connected:brass_gearbox", "create_connected:vertical_brass_gearbox", "create_connected:control_chip", "create_connected:inventory_access_port",
                             "create_connected:inventory_bridge", "bits_n_bobs:large_nixie_tube", "bits_n_bobs:nixie_board",
                             "createshufflefilter:*", "create_pattern_schematics:*", "dndesires:smart_hopper"], CRAFT,
      ("Умная логистика", "Латунные воронки с фильтром, табло, датчики запасов: завод сам знает, что ему нужно.",
       "Лента везёт всё подряд. Как отобрать только нужное?"),
      ("Smart Logistics", "Brass funnels with filters, display boards, stock sensors: the factory knows what it needs.",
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
    k("chocolate", S, ["create:bar_of_chocolate", "create:chocolate_glazed_berries", "create:chocolate_bucket", "create:builders_tea"], CRAFT,
      ("Шоколад и чай", "Какао, сахар и молоко в чаше над горелкой — шоколад; листья в горячей воде — чай строителя, с ним работается быстрее.",
       "Какао в чаше не тает. Огня мало."),
      ("Chocolate and Tea", "Cocoa, sugar and milk in a basin over a burner make chocolate; leaves in hot water make builder's tea, which speeds up work.",
       "The cocoa in the basin will not melt. Not enough fire."))
    k("confectionery", S, ["create_confectionery:*"], CRAFT,
      ("Кондитерская", "Карамель, белый и рубиновый шоколад, имбирные пряники, зефир.", "Шоколад бывает не только тёмным."),
      ("Confectionery", "Caramel, white and ruby chocolate, gingerbread, marshmallows.", "Chocolate is not only dark."))
    k("deployer", S, ["create:deployer"], BLOCK,
      ("Манипулятор", "Механическая рука с предметом: ставит, бьёт, жмёт кнопки и собирает детали за тебя.",
       "Машина умеет крутить. А нажать на кнопку?"),
      ("Deployer", "A mechanical hand holding an item: it places, hits, presses buttons and assembles parts for you.",
       "The machine can turn. But can it press a button?"))
    k("mechanical_crafter", S, ["create:mechanical_crafter", "create:crafter_slot_cover"], BLOCK,
      ("Механический верстак", "Решётка верстаков, которые крафтят большие вещи и делают это сами.",
       "Некоторые вещи не помещаются на обычный верстак."),
      ("Mechanical Crafter", "A grid of crafters that make big things, and do it on their own.", "Some things do not fit on an ordinary crafting table."))
    k("sequenced_kinetics", S, ["create:sequenced_gearshift", "create:rotation_speed_controller", "create:adjustable_chain_gearshift",
                                "create:clockwork_bearing", "create:elevator_pulley", "create:elevator_contact", "create:pulse_repeater",
                                "create:pulse_extender", "create:pulse_timer", "create_connected:sequenced_pulse_generator",
                                "create_connected:overstress_clutch", "create_connected:kinetic_bridge",
                                "create_connected:redstone_link_wildcard", "extra_gauges:*", "dndesires:omni_*", "createcasing:*automatic_clutch",
                                "dndecor:stepped_lever"], CRAFT,
      ("Тонкая настройка", "Программируемый переключатель, регулятор скорости, лифт, часы на подшипнике и счётчики сигналов.",
       "Машина работает, но всегда одинаково. Как сказать ей, что делать по шагам?"),
      ("Fine Tuning", "A programmable gearshift, a speed controller, an elevator, a clockwork bearing and signal counters.",
       "The machine works, but always the same way. How do you tell it what to do step by step?"))
    k("brass_gadgets", S, ["create:extendo_grip", "create:wand_of_symmetry", "create:linked_controller", "create:potato_cannon",
                           "dndesires:handheld_drill", "dndesires:gatling_breaker", "dndesires:spud_sentry", "dndesires:stirling_engine",
                           "creatorsword:creator_sword", "creatorsword:flywheel_mace", "creatorsword:brass_sword_pedestal",
                           "creatorsword:precision_*"], CRAFT,
      ("Латунные приспособления", "Длинная рука, жезл симметрии, пульт, картофельная пушка и меч создателя.",
       "Рука не достаёт до верхней полки. А если её удлинить?"),
      ("Brass Gadgets", "An extendo grip, a wand of symmetry, a remote, a potato cannon and the creator's sword.",
       "Your hand cannot reach the top shelf. What if you lengthen it?"))
    k("liquid_enchanting", S, ["create_enchantment_industry:*"], BLOCK,
      ("Зачарование машиной", "Горелка всполоха с книгой зачаровывает вещи на ленте, принтер копирует книги.",
       "Опыт в баке есть. Может ли машина сама вложить его в меч?"),
      ("Machine Enchanting", "A blaze burner with a book enchants items on a belt, a printer copies books.",
       "There is experience in the tank. Can a machine put it into a sword by itself?"),
      exclude=("create_enchantment_industry:creative_*", "create_enchantment_industry:*super*"))
    # ===== поезда =====
    k("trains", S, ["create:track", "create:track_station", "create:track_signal", "create:track_observer", "create:controls",
                    "create:schedule", "create:train_door", "create:train_trapdoor", "create:railway_casing", "create:contraption_controls"], CRAFT,
      ("Поезда", "Путь, станция, сигнал и пульт: собери вагон из блоков — он поедет по расписанию.",
       "Вагонетки малы. А если целый дом поставить на рельсы?"),
      ("Trains", "Track, station, signal and controls: build a carriage of blocks and it runs on a schedule.",
       "Minecarts are small. What if you put a whole house on rails?"))
    k("railway_tracks", S, ["railways:track_*"], CRAFT,
      ("Пути Steam 'n' Rails", "Пути из любой древесины, узкие и широкие, монорельс.", "Все пути одинаковые. А бывают другие?"),
      ("Steam 'n' Rails Tracks", "Track of any wood, narrow and wide, monorail.", "All tracks look the same. Are there others?"))
    k("locometal", S, ["railways:*locometal*", "railways:*hazard_stripes*", "railways:*paint_pitcher", "railways:smokestack_*"], CRAFT,
      ("Паровоз", "Локометалл, котлы, дымовые трубы и покраска: поезд, который выглядит как поезд.",
       "Вагон из досок выглядит смешно."),
      ("Locomotive", "Locometal, boilers, smokestacks and paint: a train that looks like a train.", "A carriage of planks looks funny."))
    k("couplers", S, ["railways:*coupler", "railways:*buffer", "railways:*headstock*", "railways:link_and_pin*", "railways:semaphore",
                      "railways:conductor_whistle", "railways:conductor_vent", "railways:handcar", "railways:fuel_tank",
                      "railways:portable_fuel_interface", "railways:remote_lens", "railways:benchcart", "railways:jukeboxcart"], CRAFT,
      ("Сцепки и семафоры", "Сцепки, буферы, семафор, дрезина и свисток кондуктора.", "Вагоны едут, но связать их нечем."),
      ("Couplers and Semaphores", "Couplers, buffers, a semaphore, a handcar and the conductor's whistle.", "The carriages run, but nothing links them."))
    k("conductor", S, ["railways:*conductor_cap"], ANY,
      ("Кондуктор", "Медная игрушка в фуражке водит поезд и открывает двери по сигналу свистка.",
       "Поезд есть, а машиниста нет."),
      ("Conductor", "A copper toy in a cap drives the train and opens doors when you blow the whistle.", "You have a train, but no driver."),
      entities=["railways:conductor"])
    k("hypertube", S, ["create_hypertube:*"], BLOCK,
      ("Гипертруба", "Прозрачная труба несёт тебя по базе быстрее любой вагонетки. Шапку лучше придержать.",
       "От склада до мастерской идти слишком долго."),
      ("Hypertube", "A clear tube carries you across the base faster than any minecart. Better hold on to your hat.",
       "Walking from the store to the workshop takes too long."))
    # ===== в воздух: Aeronautics и Simulated =====
    k("levitite", S, ["aeronautics:levitite", "aeronautics:pearlescent_levitite", "aeronautics:levitite_blend_bucket",
                      "aeronautics:end_stone_powder", "hotstuff:redstone_levitite", "create_dragons_plus:levitite_fragile_fluid_tank"], ANY,
      ("Левитит", "Сплав, который тянет вверх. Сколько левитита — столько тонн держит корабль.",
       "Камень Края лёгкий. Что, если сделать его ещё легче?"),
      ("Levitite", "An alloy that pulls upward. As much levitite as you have — that many tons the ship holds up.",
       "End stone is light. What if you made it lighter still?"))
    k("physics_assembly", S, ["simulated:physics_assembler", "simulated:contraption_diagram", "simulated:honey_glue",
                              "simulated:docking_connector", "simulated:*_nameplate", "simulated:engine_assembly"], BLOCK,
      ("Сборщик физики", "Превращает постройку в живое тело: у неё есть вес, инерция и центр тяжести.",
       "Постройка стоит как приклеенная. А если она будет падать и плыть?"),
      ("Physics Assembler", "It turns a structure into a living body: it has weight, inertia and a centre of mass.",
       "The structure stands as if glued. What if it could fall and float?"))
    k("envelopes", S, ["aeronautics:*envelope*", "aeronautics:adjustable_burner", "aeronautics:steam_vent"], BLOCK,
      ("Оболочка аэростата", "Горячий воздух или пар в оболочке поднимают корабль. Горелкой — регулируешь высоту.",
       "Дым от костра поднимается. Можно ли его поймать в мешок?"),
      ("Balloon Envelope", "Hot air or steam in an envelope lifts the ship. A burner sets the height.",
       "Smoke from a fire rises. Can you catch it in a bag?"))
    k("propellers", S, ["aeronautics:propeller_bearing", "aeronautics:gyroscopic_propeller_bearing", "aeronautics:smart_propeller",
                        "aeronautics:wooden_propeller", "aeronautics:andesite_propeller", "aeronautics:aviators_goggles",
                        "aeronautics:mounted_potato_cannon", "synaxis:propeller", "synaxis:propeller_blade"], CRAFT,
      ("Пропеллеры", "Подшипник пропеллера с лопастями тянет корабль вперёд, гироскоп держит его ровно.",
       "Корабль висит в воздухе. Как его толкнуть?"),
      ("Propellers", "A propeller bearing with blades pulls the ship forward, a gyroscope keeps it level.", "The ship hangs in the air. How do you push it?"))
    k("ship_sensors", S, ["simulated:altitude_sensor", "simulated:gimbal_sensor", "simulated:optical_sensor", "simulated:laser_sensor",
                          "simulated:laser_pointer", "simulated:velocity_sensor", "simulated:navigation_table"], CRAFT,
      ("Датчики корабля", "Высотомер, гироскоп, лазер и штурманский стол: корабль знает, где он и куда летит.",
       "Корабль летит вслепую."),
      ("Ship Sensors", "Altimeter, gimbal, laser and a navigation table: the ship knows where it is and where it goes.", "The ship flies blind."))
    k("ship_controls", S, ["simulated:steering_wheel", "simulated:throttle_lever", "simulated:*_handle", "simulated:copper_handle",
                           "simulated:iron_handle", "simulated:linked_typewriter", "simulated:directional_linked_receiver",
                           "simulated:modulating_linked_receiver", "simulated:redstone_accumulator", "simulated:redstone_inductor"], CRAFT,
      ("Штурвал и рычаги", "Штурвал, рычаг газа, клавиатура-передатчик: управлять кораблём с мостика.",
       "Пропеллеры есть. Как ими править?"),
      ("Wheel and Levers", "A steering wheel, a throttle, a typewriter transmitter: steer the ship from the bridge.",
       "You have propellers. How do you steer with them?"))
    k("ship_mechanics", S, ["simulated:swivel_bearing", "simulated:torsion_spring", "simulated:spring", "simulated:rope_winch",
                            "simulated:rope_connector", "simulated:rope_coupling", "simulated:auger_shaft", "simulated:auger_cog",
                            "simulated:analog_transmission", "simulated:directional_gearshift", "simulated:*_portable_engine",
                            "simulated:plunger_launcher", "simulated:redstone_magnet", "simulated:gyroscopic_mechanism",
                            "simulated:*_symmetric_sail", "hotstuff:*", "compactflap:*"], CRAFT,
      ("Механика кораблей", "Поворотный подшипник, пружины, лебёдка, магнит и переносной двигатель.",
       "Корабль собран, но ничего в нём не двигается."),
      ("Ship Mechanics", "A swivel bearing, springs, a winch, a magnet and a portable engine.", "The ship is built, but nothing on it moves."))
    k("aeroworks", S, ["aeroworks:*"], CRAFT,
      ("Пульты Aeroworks", "Штурвальные колонки, джойстики, педали и сервоприводы для кабины.", "Мостик пустой."),
      ("Aeroworks Panels", "Control columns, joysticks, pedals and servos for the cockpit.", "The bridge is empty."))
    k("dash_panels", S, ["dashpanels:*"], CRAFT,
      ("Приборная панель", "Кнопки, тумблеры, лампочки и навшар на одной панели.", "Рычагов слишком много, и все разные."),
      ("Dash Panels", "Buttons, switches, bulbs and a navball on one panel.", "Too many levers, and all different."))
    k("hydraulics", S, ["aeronautics_utility_objects:*", "linearbearing:*", "kineticgrip:*"], CRAFT,
      ("Гидравлика", "Цилиндры, шарниры и линейный подшипник: сложить крыло, выдвинуть шасси.",
       "Вращение есть. А как толкать по прямой?"),
      ("Hydraulics", "Cylinders, hinges and a linear bearing: fold a wing, extend the landing gear.", "You have rotation. How do you push in a straight line?"),
      exclude=("aeronautics_utility_objects:creative_*",))
    k("jet_engines", S, ["aeroengineering:engine_*", "aeroengineering:large_engine_fan", "aeroengineering:airflow_*",
                         "aeroengineering:aviation_*", "aeroengineering:compressor_component", "aeroengineering:gas_turbine_gearbox",
                         "aeroengineering:copycat_engine_*", "aeroengineering:folding_landing_gear_bearing",
                         "aeroengineering:adjustable_copycat_*", "aeroengineering:netherite_powder", "aeroengineering:prop*"], CRAFT,
      ("Реактивный двигатель", "Компрессор, камера сгорания, турбина и форсаж на авиационном керосине.",
       "Пропеллер быстр, но этого мало."),
      ("Jet Engine", "A compressor, a combustor, a turbine and an afterburner on aviation kerosene.", "A propeller is fast, but not fast enough."))
    k("missiles", S, ["aeroengineering:*missile*", "aeroengineering:airborne_radar", "aeroengineering:hud_display",
                      "aeroengineering:coordinate_form"], CRAFT,
      ("Ракеты", "Сборочный стол ракет, тяга и бортовой радар: ракета сама найдёт цель.", "Пушка бьёт прямо. А цель уходит."),
      ("Missiles", "A missile assembly station, thrusters and an airborne radar: the missile finds its own target.",
       "A cannon fires straight. And the target dodges."))
    k("thrusters", S, ["createthrusters:*thruster*", "createthrusters:thruster_*", "createthrusters:*_bearing", "createthrusters:fuel_oxidizer",
                       "createthrusters:*solid_fuel", "createthrusters:blackstone_*", "createthrusters:propulsion_upgrade_*",
                       "createthrusters:industrial_motor", "createthrusters:alternator", "createthrusters:andesite_cable",
                       "createthrusters:*ratchet_cogwheel", "createthrusters:*gearbox", "createthrusters:*gearshift",
                       "createthrusters:*variable_transmission", "createthrusters:scissor_*", "createthrusters:physics_gantry_*",
                       "createthrusters:powered_zipline", "createthrusters:rope_knot", "createthrusters:claw",
                       "createthrusters:entity_launcher", "createthrusters:processing_upgrade_*", "createthrusters:smart_*"], CRAFT,
      ("Маневровые двигатели", "Двигатели на топливе и окислителе: тяга в любую сторону без пропеллера.",
       "Пропеллер толкает только вперёд."),
      ("Thrusters", "Engines on fuel and oxidizer: thrust in any direction without a propeller.", "A propeller only pushes forward."),
      exclude=("createthrusters:creative_*", "createthrusters:oxidized_creative_blaze_cake"))
    k("ship_computers", S, ["createthrusters:*"], CRAFT,
      ("Бортовой компьютер", "Процессоры, память, диски и голограмма мира: корабль ведёт себя сам.",
       "Корабль большой, а пилот один."),
      ("Ship Computer", "Processors, memory, disks and a world hologram: the ship flies itself.", "The ship is big and there is one pilot."),
      exclude=("createthrusters:creative_*", "createthrusters:oxidized_creative_blaze_cake",
               "createthrusters:music_disc_*"))
    k("flight_control", S, ["create_flight_control:*"], CRAFT,
      ("Автопилот", "Компьютер полёта держит высоту и курс, векторные двигатели ведут корабль по маршруту.",
       "Держать штурвал часами устаёшь."),
      ("Autopilot", "A flight computer holds altitude and heading, vector thrusters fly the ship along a route.",
       "Holding the wheel for hours is tiring."),
      exclude=("create_flight_control:creative_*", "create_flight_control:smart_vector_ion_thruster*"))
    k("platinum", S, ["createpropulsion:platinum_*", "createpropulsion:raw_platinum*", "createpropulsion:*platinum_ore",
                      "createpropulsion:crushed_raw_platinum", "create:crushed_raw_platinum", "createpropulsion:*platinum_casing",
                      "createpropulsion:tempered*"], ANY,
      ("Платина", "Тугоплавкий металл из глубин: из него — баки и двигатели, которые выдерживают жар.",
       "Глубоко под землёй — тусклая белая руда."),
      ("Platinum", "A heat-proof metal from the depths: it makes tanks and engines that withstand the heat.",
       "Deep underground — a dull white ore."))
    k("propulsion", S, ["createpropulsion:*"], CRAFT,
      ("Реактивная тяга", "Двигатели на твёрдом и жидком топливе, крылья и лидар. Корабль больше не спрашивает разрешения у ветра.",
       "Винт шумит и еле тянет. Кораблю нужна сила побольше."),
      ("Jet Thrust", "Engines on solid and liquid fuel, wings and a lidar. The ship no longer asks the wind for permission.",
       "The propeller is loud and barely pulls. The ship needs more force."),
      exclude=("createpropulsion:creative_*", "createpropulsion:ion_thruster", "createpropulsion:vector_thruster",
               # устаревшие адаптеры наклона: в 2.1 без текстуры (чёрно-фиолетовые), их заменили новые — решение 16.12
               "createpropulsion:tilt_adapter", "createpropulsion:advanced_tilt_adapter"))
    # ===== на земле и под водой =====
    k("wheels", S, ["offroad:*", "create_lnl:*"], CRAFT,
      ("Колёса", "Шины, крепления и подъёмник: машина едет по любой земле.", "Корабль летает. А по земле?"),
      ("Wheels", "Tyres, mounts and a lift: the vehicle drives over any ground.", "The ship flies. What about the ground?"))
    k("tracks", S, ["tracks:*"], CRAFT,
      ("Гусеницы", "Гусеница с ведущим колесом пройдёт там, где колесо застрянет.", "Колёса вязнут в болоте."),
      ("Caterpillar Tracks", "A track with a drive wheel goes where a wheel would get stuck.", "Wheels sink into the swamp."))
    k("walkers", S, ["let_it_walk:*"], CRAFT,
      ("Шагоход", "Суставы, ступни и ядро ходьбы: машина на ногах лезет в гору и по стенам.",
       "Колёса не лезут на скалу. А ноги?"),
      ("Walker", "Joints, feet and a walker core: a machine on legs climbs hills and walls.", "Wheels cannot climb a cliff. Can legs?"))
    k("submarines", S, ["create_submarine:*"], CRAFT,
      ("Подлодка", "Балластные цистерны, сонар, кислород и винт: корабль под водой.", "Под водой что-то есть. Как туда спуститься надолго?"),
      ("Submarine", "Ballast tanks, sonar, oxygen and a propeller: a ship underwater.", "There is something under the water. How do you go down there for long?"),
      exclude=("create_submarine:creative_*",))
    k("high_seas", S, ["create_high_seas:*"], CRAFT,
      ("Морское дело", "Якорь, руль, вёсла, буй и лодочный мотор.", "Корабль на воде крутится от ветра."),
      ("Seafaring", "An anchor, a rudder, oars, a buoy and a boat engine.", "The ship on the water spins in the wind."))
    # Create: The Abyss в реестре сервера полной сборки нет (не грузится) — знания нет
    k("cables_and_links", S, ["drivebysable:*", "vsfluidlink:*"], CRAFT,
      ("Кабели и шланги", "Кабельные шины, шланги и цепи между кораблями: сигнал, вещи и жидкость на ходу.",
       "Два корабля рядом, но живут каждый сам по себе."),
      ("Cables and Hoses", "Cable buses, hoses and chains between ships: signal, items and fluid on the move.",
       "Two ships side by side, but each lives on its own."))
    k("synaxis", S, ["synaxis:*"], CRAFT,
      ("Думающие схемы", "Машина получает рассудок: сама считает, сравнивает и держит равновесие, и всё это без красной пыли.",
       "Сигнал знает только «да» и «нет». А машине нужно «чуть-чуть»."),
      ("Thinking Circuits", "The machine gets a mind: it counts, compares and keeps its balance, all without red dust.",
       "A signal knows only “yes” and “no”. The machine needs “a little”."))
    k("structure_tools", S, ["create_aeronautics_toolgun:*", "buildinggadgets2:*"], CRAFT,
      ("Строительные гаджеты", "Магнитная пушка носит постройки, гаджеты строят, копируют и разбирают по шаблону.",
       "Палочка ставит ряд. А если нужен целый этаж?"),
      ("Building Gadgets", "A magnetic gun carries structures, gadgets build, copy and dismantle by template.",
       "A wand places a row. What if you need a whole floor?"),
      exclude=("create_aeronautics_toolgun:creative_*", "buildinggadgets2:*creative*"))
    # ===== энергия и топливо =====
    k("oil", S, ["createdieselgenerators:pumpjack_*", "createdieselgenerators:oil_scanner", "createdieselgenerators:crude_oil_bucket",
                 "createdieselgenerators:distillation_controller", "createdieselgenerators:bulk_fermenter", "createdieselgenerators:canister",
                 "createdieselgenerators:oil_barrel", "createdieselgenerators:*_bucket"], BLOCK,
      ("Нефть", "Сканер ищет нефть под землёй, станок-качалка поднимает её, колонна делит на бензин и дизель.",
       "Под равниной что-то чёрное и жидкое."),
      ("Oil", "A scanner finds oil underground, a pumpjack brings it up, a column splits it into gasoline and diesel.",
       "Something black and liquid under the plain."))
    k("diesel_engines", S, ["createdieselgenerators:*diesel_engine", "createdieselgenerators:engine_*", "createdieselgenerators:burner",
                            "create_smart_diesel_generator:*"], BLOCK,
      ("Дизельный двигатель", "Топливо горит в цилиндрах — сила как у паровоза, а места нужно втрое меньше.",
       "Пар силён, но котёл огромный."),
      ("Diesel Engine", "Fuel burns in the cylinders — the power of a locomotive in a third of the space.", "Steam is strong, but the boiler is huge."))
    k("diesel_tools", S, ["createdieselgenerators:*"], CRAFT,
      ("Химия и асфальт", "Огнемёт-распылитель, зажигалка, формы для литья, асфальт и щепа.", "Из нефти выходит не только топливо."),
      ("Chemistry and Asphalt", "A chemical sprayer, a lighter, casting molds, asphalt and wood chips.", "Oil gives more than fuel."))
    k("electricity", S, ["createaddition:alternator", "createaddition:electric_motor", "createaddition:*connector", "createaddition:*spool",
                         "createaddition:*_wire", "createaddition:*_rod", "createaddition:capacitor", "createaddition:modular_accumulator",
                         "createaddition:tesla_coil", "createaddition:portable_energy_interface", "createaddition:rolling_mill",
                         "createaddition:digital_adapter", "createaddition:redstone_relay", "createaddition:electrum_*",
                         "createaddition:barbed_wire", "createaddition:electric_pump", "createaddition:servo_motor", "createaddition:zinc_sheet",
                         "createaddition:electrum_amulet", "createaddition:spool"], CRAFT,
      ("Электричество", "Генератор превращает вращение в ток, провода несут его далеко, мотор — обратно во вращение.",
       "Вращение не протянешь через всю базу. А если в провод?"),
      ("Electricity", "An alternator turns rotation into current, wires carry it far, a motor turns it back into rotation.",
       "You cannot run rotation across the whole base. What about through a wire?"))
    k("biofuel", S, ["createaddition:*"], CRAFT,
      ("Биотопливо", "Биомасса, масло из семян, спирт и торты на них: топливо растёт на грядке.", "Топливо кончится. Его можно вырастить?"),
      ("Biofuel", "Biomass, seed oil, ethanol and cakes: fuel grows in the garden.", "Fuel runs out. Can you grow it?"),
      exclude=("createaddition:creative_*",))
    # ===== снаряжение =====
    k("sa_gear", S, ["create_sa:*_pickaxe", "create_sa:*_axe", "create_sa:*_shovel", "create_sa:*_hoe", "create_sa:*_sword",
                     "create_sa:*_helmet", "create_sa:*_chestplate", "create_sa:*_leggings", "create_sa:*_boots", "create_sa:zinc_handle",
                     "create_sa:blazing_*", "create_sa:experience_*"], CRAFT,
      ("Снаряжение мастера", "Медь, цинк и латунь в инструментах, экзоскелет и реактивный ранец.", "Обычный ранец не летает."),
      ("Engineer's Gear", "Copper, zinc and brass tools, an exoskeleton and a jetpack.", "An ordinary pack does not fly."),
      exclude=("create_sa:netherite_*",))
    k("sa_machines", S, ["create_sa:*"], CRAFT,
      ("Механика в дорогу", "Дрон, ручной бур, огнемёт, крюк из венчика. То, что стояло в мастерской, теперь помещается в руках.",
       "Машина хороша, только с места не сдвинется. А если сделать её поменьше?"),
      ("Machines to Go", "A drone, a hand drill, a flamethrower, a hook made from a whisk. What used to fill the workshop now fits in your hands.",
       "The machine is good, but it will not budge. What if you made it smaller?"),
      exclude=("create_sa:creative_*", "create_sa:netherite_*"))
    k("air_tank", S, ["sophisticatedairtank:*"], CRAFT,
      ("Баллон за спиной", "Рюкзак со сжатым воздухом для ранца и водолазного шлема.", "Воздуха в баллоне хватает ненадолго."),
      ("Air Tank Pack", "A pack of compressed air for the jetpack and the diving helmet.", "The air in the tank does not last long."))
    # Create: Octo Arms 2.0 (мод tentaworks; задача 20, Батыр скачал руками 16.12): ранец со щупальцами — стадия 4 (заметка 13)
    k("octo_rig", S, ["tentaworks:*"], CRAFT,
      ("Щупальцевый ранец", "Баллон за спиной и четыре пневматических щупальца: по стенам, по потолку, по борту корабля. "
       "С двумя манипуляторами щупальца копают, ставят блоки и хватают мобов.",
       "Баллон с воздухом, а к нему — руки, которых у людей нет."),
      ("Tentacle Rig", "An air tank on your back and four pneumatic tentacles: up walls, across ceilings, along a ship's hull. "
       "With two actuators the tentacles dig, place blocks and grab mobs.",
       "An air tank, and attached to it — arms people do not have."),
      # щупальце и манипулятор (и их заготовки) — детали пошаговой сборки Create: их делают машины, а машины знаний не
      # спрашивают. В знании они замкнули бы его на себя (аудит: тупик) — оставлены деталями стадии 4 без знания
      exclude=("tentaworks:incomplete_*", "tentaworks:tentacle", "tentaworks:actuator"))
    k("radar", S, ["create_radar:*"], CRAFT,
      ("Радар", "Тарелка видит корабли и мобов далеко вокруг, контроллер огня наводит пушки.", "Враг приходит из-за горизонта."),
      ("Radar", "A dish sees ships and mobs far around, a fire controller aims the guns.", "The enemy comes from beyond the horizon."),
      exclude=("create_radar:creative_*",))
    # ===== пушки =====
    k("cannon_basics", S, ["createbigcannons:cannon_mount", "createbigcannons:fixed_cannon_mount", "createbigcannons:cannon_mount_extension",
                           "createbigcannons:yaw_controller", "createbigcannons:cannon_loader", "createbigcannons:ram_*",
                           "createbigcannons:worm*", "createbigcannons:cannon_carriage", "createbigcannons:pair_of_cannon_wheels",
                           "createbigcannons:log_cannon_*", "createbigcannons:wrought_iron_*", "createbigcannons:cast_iron_*",
                           "createbigcannons:bronze_*", "createbigcannons:powder_charge", "createbigcannons:empty_powder_charge",
                           "createbigcannons:packed_gunpowder", "createbigcannons:gunpowder_pinch", "createbigcannons:solid_shot",
                           "createbigcannons:shot_balls", "createbigcannons:bag_of_grapeshot", "createbigcannons:mortar_stone*",
                           "createbigcannons:*_fuze", "createbigcannons:traffic_cone", "createbigcannons:gas_mask"], CRAFT,
      ("Большие пушки", "Ствол, казённик, лафет и заряд: пушка, которая пробивает стены.", "Картофельная пушка — игрушка."),
      ("Big Cannons", "A barrel, a breech, a carriage and a charge: a cannon that breaks walls.", "The potato cannon is a toy."),
      exclude=("createbigcannons:*autocannon*",))
    k("cannon_foundry", S, ["createbigcannons:*_cast_mould", "createbigcannons:basin_foundry_lid", "createbigcannons:casting_sand",
                            "createbigcannons:molten_*", "createbigcannons:cannon_builder", "createbigcannons:cannon_drill",
                            "createbigcannons:cannon_welder", "createbigcannons:unbored_*", "createbigcannons:steel_*",
                            "createbigcannons:built_up_steel_*", "createbigcannons:thick_steel_*", "createbigcannons:*_steel_*",
                            "createbigcannons:block_armor_inspection_tool", "createbigcannons:cannon_crafting_wand"], CRAFT,
      ("Литейная", "Формы, расплавленный металл, сверло и сварка: стволы из чугуна и стали любой длины.",
       "Ствол из блоков слабый. А если отлить целиком?"),
      ("Foundry", "Moulds, molten metal, a drill and a welder: barrels of cast iron and steel of any length.",
       "A barrel of blocks is weak. What if you cast it whole?"),
      exclude=("createbigcannons:*nethersteel*", "createbigcannons:*autocannon*"))
    k("cannon_shells", S, ["createbigcannons:*_shell", "createbigcannons:ap_shot", "createbigcannons:*guncotton", "createbigcannons:nitropowder",
                           "createbigcannons:*nitro", "createbigcannons:big_cartridge*", "createbigcannons:tracer_tip"], CRAFT,
      ("Снаряды", "Фугасный, бронебойный, шрапнель, дымовой, жидкостный: каждый для своего дела.", "Ядро просто бьёт. А если оно взорвётся?"),
      ("Shells", "High explosive, armour piercing, shrapnel, smoke, fluid: each for its own job.", "A shot just hits. What if it explodes?"))
    k("autocannons", S, ["createbigcannons:*autocannon*", "createbigcannons:*machine_gun*", "createbigcannons:quickfiring_mechanism",
                         "createbigcannons:recoil_spring", "createbigcannons:partial_recoil_spring", "createbigcannons:spring_wire",
                         "createbigcannons:partial_*_breech_extractor"], CRAFT,
      ("Автопушка", "Пружина отката и обойма: очередь вместо одного выстрела.", "Большая пушка перезаряжается долго."),
      ("Autocannon", "A recoil spring and a magazine: a burst instead of a single shot.", "The big cannon reloads slowly."),
      exclude=("createbigcannons:creative_*", "createbigcannons:*nethersteel*"))
    k("cbc_advanced", S, ["cbc_at:*", "cbcatfix:*"], CRAFT,
      ("Пушки нового поколения", "Ракетные установки, подкалиберные снаряды, дульные тормоза и глушители.",
       "Снаряд летит медленно, и враг успевает уйти."),
      ("Next-Generation Guns", "Rocket pods, sabot rounds, muzzle brakes and silencers.", "The shell flies slowly and the enemy gets away."),
      exclude=("cbc_at:*nethersteel*", "cbc_at:creative_*"))
    k("cryo_cannon", S, ["cbc_cryo_cannon:*"], CRAFT,
      ("Криопушка", "Снаряды из криолита замораживают — заражённая плоть от холода не растёт.",
       "Огонь заражение не берёт. А холод?"),
      ("Cryo Cannon", "Cryolite rounds freeze — infected flesh does not grow in the cold.", "Fire does not stop the infection. What about cold?"))
    # ===== связь, деньги, машины =====
    k("computers", S, ["computercraft:*", "ccsconnector:*"], CRAFT,
      ("Компьютеры", "Компьютер, монитор, модем и черепашка-робот: программа управляет заводом.", "Сигналов стало слишком много. Кто их считает?"),
      ("Computers", "A computer, a monitor, a modem and a turtle robot: a program runs the factory.", "There are too many signals now. Who counts them?"),
      exclude=("computercraft:computer_command", "computercraft:*creative*"))
    k("numismatics", S, ["numismatics:*"], CRAFT,
      ("Своя лавка и банк", "Автомат торгует, банкомат хранит, карта помнит счёт. Монеты работают, пока ты спишь.",
       "Чтобы продать одну вещь, приходится весь день стоять рядом."),
      ("Your Own Shop and Bank", "The vendor sells, the bank terminal keeps, the card remembers the balance. Your coins work while you sleep.",
       "To sell a single thing you have to stand beside it all day."),
      exclude=("numismatics:creative_*", "numismatics:spur", "numismatics:bevel", "numismatics:sprocket", "numismatics:cog",
               "numismatics:crown", "numismatics:sun"))
    k("radios", S, ["simpleradio:*"], CRAFT,
      ("Рация", "Голос по радио: рация в руке, приёмник с динамиком на базе.", "Друг далеко, а кричать бесполезно."),
      ("Radio", "Voice over radio: a walkie-talkie in hand, a receiver with a speaker at the base.", "Your friend is far away and shouting is useless."))
    k("mob_spawners", S, ["create_mob_spawners:*"], BLOCK,
      ("Механический спавнер", "Ловушка для душ и машина, которая выращивает мобов из жидкой души.",
       "Мобов мало, а кости нужны."),
      ("Mechanical Spawner", "A soul catcher and a machine that grows mobs from liquid soul.", "There are few mobs, and you need bones."))
    # ===== импланты (Chromeware) =====
    k("cyber_surgery", S, ["chromeware:surgery_chair", "chromeware:augment_table", "chromeware:body_pod", "chromeware:empty_syringe",
                           "chromeware:blood_syringe", "chromeware:*immunosuppressant*", "chromeware:neofiber", "chromeware:chitin",
                           "chromeware:mechatronic_core", "chromeware:bioconductor", "chromeware:severed_limb", "chromeware:body"], BLOCK,
      ("Кушетка имплантов", "Кушетка рипердока и подавители отторжения: тело принимает металл.",
       "Кресло, лампа, тонкие лезвия. Кому-то здесь уже меняли глаза."),
      ("Implant Chair", "A ripperdoc's chair and rejection suppressants: the body accepts metal.",
       "A chair, a lamp, thin blades. Someone has had their eyes changed here."),
      entities=["chromeware:surgery_seat"])
    k("cyber_optics", S, ["chromeware:kiroshi_*", "chromeware:clairvoyant", "chromeware:deep_field_visual_interface",
                          "chromeware:visual_cortex_support", "chromeware:trajectory_analysis", "chromeware:threat_evac",
                          "chromeware:atomic_sensors", "chromeware:biomonitor"], CRAFT,
      ("Оптика", "Глаза Kiroshi приближают, подсвечивают врагов и видят сквозь дым. Иногда кажется, что через них смотришь не только ты.",
       "Глаз видит не всё. А если заменить его?"),
      ("Optics", "Kiroshi eyes zoom, highlight enemies and see through smoke. Sometimes it feels as if you are not the only one looking through them.",
       "The eye does not see everything. What if you replace it?"))
    k("cyber_limbs", S, ["chromeware:cyber_*", "chromeware:mantis_*", "chromeware:gorilla_*", "chromeware:lynx_*", "chromeware:monowire*",
                         "chromeware:projectile_launch_system", "chromeware:pls_shotgun", "chromeware:chest_machine_gun",
                         "chromeware:fortified_ankles", "chromeware:ankles_long_jump", "chromeware:spring_joints", "chromeware:jenkins_*",
                         "chromeware:reinforced_tendons", "chromeware:titanium_bones", "chromeware:dense_marrow", "chromeware:bionic_joints",
                         "chromeware:subdermal_armor", "chromeware:carapace*", "chromeware:epimorphic_skeleton", "chromeware:kinetic_frame",
                         "chromeware:handle_wrap", "chromeware:built_in_cooker"], CRAFT,
      ("Кибер-руки и ноги", "Клинки богомола, руки гориллы, моноструна, прыжковые лодыжки и титановые кости.",
       "Рука устаёт и ломается. А железная?"),
      ("Cyber Limbs", "Mantis blades, gorilla arms, a monowire, jumping ankles and titanium bones.", "An arm tires and breaks. What about an iron one?"))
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
                          "chromeware:para_bellum", "chromeware:time_clock", "chromeware:self_ice", "chromeware:capri_relic"], CRAFT,
      ("Кибер-органы", "Второе сердце, насосы крови, адреналин, камуфляж и щиты: тело работает лучше, чем задумано.",
       "Сердце бьётся одно. А если их будет два?"),
      ("Cyber Organs", "A second heart, blood pumps, adrenaline, camouflage and shields: the body works better than designed.",
       "There is one heart beating. What if there were two?"))
    k("sandevistan", S, ["chromeware:sandevistan*", "chromeware:berserk*", "chromeware:zetatech_berserk", "chromeware:overclock"], CRAFT,
      ("Сандевистан и Берсерк", "Время замедляется, тело не чувствует боли. Цена — перегрев и рассудок.",
       "Мир слишком быстрый. А если ускорить себя?"),
      ("Sandevistan and Berserk", "Time slows, the body feels no pain. The price is overheating and your sanity.",
       "The world is too fast. What if you sped yourself up?"),
      exclude=("chromeware:sandevistan_apogee",))
    k("cyberdecks", S, ["chromeware:cyberdeck*", "chromeware:ram_*", "chromeware:camillo_ram_manager", "chromeware:os_*",
                        "chromeware:netrunning_shard", "chromeware:data_shard", "chromeware:ex_disk", "chromeware:ice_*"], CRAFT,
      ("Кибердека", "Дека в голове и оперативная память: взлом чужих имплантов на расстоянии.", "У врага тоже импланты. Их можно взломать?"),
      ("Cyberdeck", "A deck in your head and RAM: hack other people's implants from a distance.", "The enemy has implants too. Can they be hacked?"))
    k("quickhacks", S, ["chromeware:quickhack_*"], CRAFT,
      ("Быстрые взломы", "Перегрев, короткое замыкание, перезагрузка оптики, сбой оружия — по одному щелчку.",
       "Дека есть, но что ей делать?"),
      ("Quickhacks", "Overheat, short circuit, optics reboot, weapon glitch — with a single click.", "You have a deck, but what should it do?"),
      exclude=("chromeware:quickhack_*_t5", "chromeware:quickhack_blackwall_gateway", "chromeware:quickhack_system_collapse",
               "chromeware:quickhack_suicide", "chromeware:quickhack_cyberpsychosis"))
    k("chrome_shards", S, ["chromeware:*_shard", "chromeware:relic*", "chromeware:admin_book"], ANY,
      ("Осколки навыков", "Чипы с записанным умением: шахтёр, фермер, рыбак, инженер — вставь и умей.",
       "Чужое умение записано на чипе."),
      ("Skill Shards", "Chips with a recorded skill: miner, farmer, fisher, engineer — slot it in and know how.", "Someone's skill is recorded on a chip."),
      exclude=("chromeware:netrunning_shard", "chromeware:data_shard", "chromeware:admin_book", "chromeware:relic", "chromeware:relic_*"))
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
      ("Разум роя", "Огромные твари направляют заражённых: Прото-Разум, Гинденбург, Гаубица, Осадный. Убей голову — тело распадётся.",
       "Заражённые идут вместе, будто ими кто-то командует."),
      ("The Hivemind", "Huge creatures direct the infected: Proto Hivemind, Hindenburg, Howitzer, Sieger. Kill the head and the body falls apart.",
       "The infected move together, as if someone commands them."),
      entities=[f"spore:{e}" for e in SPORE_GIANTS])
    k("infested_land", S, ["spore:infested_*", "spore:growth_mycelium", "spore:growths_big", "spore:growths_small", "spore:mycelium_*",
                           "spore:rooted_*", "spore:rotten_*", "spore:biomass", "spore:biomass_block", "spore:biomass_bulb",
                           "spore:*biomass_block", "spore:reforged_biomass_*", "spore:freeze_burned_biomass", "spore:frozen_decayed_biomass",
                           "spore:blomfung", "spore:bloomfung2", "spore:glowshroom", "spore:fungal_*", "spore:hardened_bind",
                           "spore:frozen_remains", "spore:fungal_stem_sapling", "spore:calcified_biomass_block"], FIND,
      ("Заражённая земля", "Грибница прорастает в камень, землю и дерево. Всё, к чему она прикоснулась, гниёт.",
       "Земля здесь мягкая, тёплая и как будто дышит."),
      ("Infested Land", "The mycelium grows into stone, earth and wood. Everything it touches rots.", "The ground here is soft, warm and seems to breathe."),
      exclude=("spore:fungal_burger", "spore:fungal_sauce", "spore:rotten_syringe", "spore:fungal_bonemeal"))
    k("spore_lab", S, ["spore:syringe", "spore:*_syringe", "spore:syringe_gun", "spore:*_reagent", "spore:*_agent", "spore:*_vial",
                       "spore:incubator", "spore:surgery_table", "spore:scanner", "spore:cdu", "spore:pci", "spore:compound",
                       "spore:ice_canister", "spore:documents", "spore:circuit_board", "spore:lab_*", "spore:laboratory_bed",
                       "spore:*laboratory_block*", "spore:halogen_light", "spore:broken_halogen_light", "spore:cabinet", "spore:container",
                       "spore:*reinforced_door", "spore:vent_*", "spore:rusted_vent_plate", "spore:iron_ladder", "spore:outpost_watcher",
                       "spore:gas_mask", "spore:respirator", "spore:fungal_bonemeal", "spore:zoaholic", "spore:bile", "spore:acid",
                       "spore:bucket_of_bile", "spore:crusted_bile", "spore:amethyst_dust"], ANY,
      ("Лаборатория заражения", "Шприцы, реагенты, инкубатор и сканер: изучить заразу, чтобы бить её её же оружием.",
       "В заброшенной лаборатории остались записи и пробирки."),
      ("Infection Lab", "Syringes, reagents, an incubator and a scanner: study the plague to fight it with its own weapons.",
       "Notes and vials were left in an abandoned lab."))
    k("spore_weapons", S, ["spore:cleaver", "spore:greatsword", "spore:saber", "spore:rapier", "spore:scythe", "spore:sickle",
                           "spore:halberd", "spore:maul", "spore:mace", "spore:knife", "spore:spike", "spore:boomerang", "spore:reaver",
                           "spore:terroriser", "spore:armads", "spore:mistmaker", "spore:bile_blaster", "spore:infected_*",
                           "spore:combat_*", "spore:shield", "spore:r_elytron", "spore:r_wing"], CRAFT,
      ("Оружие из плоти", "Клинки из костей и когтей заражённых: они растут и чинятся сами.", "Кость заражённого острее стали."),
      ("Flesh Weapons", "Blades of the infected's bones and claws: they grow and mend themselves.", "An infected bone is sharper than steel."))
    k("spore_armor", S, ["spore:inf_*", "spore:plated_*", "spore:living_*", "spore:flesh_horse_armor", "spore:armor_plate",
                         "spore:compound_plate"], CRAFT,
      ("Живая броня", "Пластины и панцири заражённых: броня, которая срастается после удара.", "Панцирь развитого не пробила даже стрела."),
      ("Living Armor", "Plates and shells of the infected: armor that knits together after a blow.", "Not even an arrow pierced the evolved one's shell."),
      exclude=("spore:living_core",))
    k("spore_food", S, ["spore:fungal_burger", "spore:fungal_sauce", "spore:heart_*", "spore:roasted_*", "spore:*_kebab", "spore:*_soup",
                        "spore:*_stew", "spore:sausage", "spore:biomass_bacon", "spore:brain_noodles", "spore:eldritch_sushi",
                        "spore:meaty_icecream", "spore:slice_of_heartpie", "spore:stuffed_*", "spore:amalgamated_roast",
                        "spore:fried_wing_membrane", "spore:tendon_gum"], CRAFT,
      ("Еда из заражённых", "Если очень голоден — можно и это. Не всё из этого безопасно.", "Мясо заражённых пахнет… съедобно?"),
      ("Infected Food", "If you are very hungry — even this. Not all of it is safe.", "The infected's meat smells… edible?"))
    k("inquisition", S, ["sporeinquisition:*"], ANY,
      ("Инквизиция", "Отряды в чёрном сжигают заражённых и всех, кто рядом. Их оружие — холод и огонь.",
       "Люди в чёрных доспехах жгут заражённое поле."),
      ("The Inquisition", "Squads in black burn the infected and everyone near them. Their weapons are cold and fire.",
       "People in black armor burn an infected field."))
    # ===== ОРИОН и Жива =====
    k("orion_machines", S, ["vivacore:armor_plate", "vivacore:armor_plate_infected", "vivacore:combat_chip", "vivacore:servo",
                            "vivacore:servo_infected", "vivacore:power_actuator", "vivacore:turbine_module", "vivacore:optical_sensor",
                            "vivacore:nanite_suspension"], MOB,
      ("Машины ОРИОНа", "Дроны, пехота, снайперы, танки и вертолёты. Программа ещё работает — и считает тебя чужим.",
       "Над лесом жужжит дрон. На нём тот же знак, что на обломках."),
      ("ORION Machines", "Drones, infantry, snipers, tanks and helicopters. The program still runs — and counts you as an outsider.",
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
    k("ac_toxic", S, [AC + "radrock*", AC + "*uranium*", AC + "acid*", AC + "hazmat_*", AC + "nuclear_*", AC + "fissile_core",
                      AC + "radon_*", AC + "radgill*", AC + "cooked_radgill", AC + "toxic_paste", AC + "sulfur*", AC + "unrefined_waste",
                      AC + "waste_drum", AC + "green_soylent", AC + "remote_detonator", AC + "raygun", AC + "cinder_*",
                      AC + "polymer_plate", AC + "charred_remnant", AC + "spelunkie", AC + "enigmatic_engine", AC + "ominous_catalyst"], ANY,
      ("Токсичные пещеры", "Зелёный свет, кислотные озёра и уран. Защитный костюм обязателен, а ядерная бомба — только для отчаянных.",
       "Под землёй светится зелёным, и в горле першит."),
      ("Toxic Caves", "Green light, acid lakes and uranium. A hazmat suit is a must, and the nuclear bomb is only for the desperate.",
       "Underground something glows green, and your throat itches."),
      entities=[AC + "nucleeper", AC + "radgill", AC + "brainiac", AC + "gammaroach", AC + "raycat", AC + "nuclear_bomb"])
    k("ac_tremorzilla", S, [AC + "tremorzilla_egg"], MOB,
      ("Тремордзилла", "Атомный ящер. Его дыхание — луч, который плавит камень. Говорят, его можно приручить.",
       "В токсичных пещерах лежит огромное яйцо, и оно тёплое."),
      ("Tremorzilla", "An atomic lizard. Its breath is a beam that melts stone. They say it can be tamed.",
       "A huge egg lies in the toxic caves, and it is warm."),
      entities=[AC + "tremorzilla"])
    # --- Create: Gunsmithing: оружие из мастерской Create ---
    CG = "cgs:"
    k("cgs_metals", S, [CG + "lead_*", CG + "raw_lead*", CG + "deepslate_lead_ore", CG + "steel_*", CG + "niter", CG + "sulfur*", CG + "guano",
                        CG + "charcoal_dust"], ANY,
      ("Свинец, сталь и селитра", "Из свинца льют пули, из стали — стволы, из селитры и серы делают порох.", "Чем зарядить ружьё, если пороха мало?"),
      ("Lead, Steel and Niter", "Lead makes bullets, steel makes barrels, niter and sulfur make powder.", "What to load a gun with when powder runs short?"))
    k("cgs_ammo", S, [CG + "round_*", CG + "shell_*", CG + "paper_cartridge", CG + "paper_shot", CG + "nail",
                      CG + "nail_steel", CG + "press_form_*"], CRAFT,
      ("Патроны", "Гильзы, капсюли и пули под пресс Create: на револьвер, дробовик и пулемёт.", "Пуля, порох, гильза. Как собрать их вместе?"),
      ("Ammunition", "Cases, primers and bullets for the Create press: for the revolver, shotgun and gatling.", "Bullet, powder, case. How to put them together?"))
    k("cgs_guns", S, [CG + "revolver", CG + "shotgun*", CG + "gatling*", CG + "flintlock*", CG + "nailgun*", CG + "launcher*", CG + "blazegun",
                      CG + "ballistazooka", CG + "scope", CG + "stock",
                      CG + "blunderbuss_*", CG + "long_barrel", CG + "hammer*", CG + "auto_fire", CG + "bayonet", CG + "big_bayonet",
                      CG + "steam_engine", CG + "spear", CG + "axe*"], CRAFT,
      ("Оружейная мастерская", "Револьвер, дробовик, пулемёт Гатлинга, гвоздомёт и ракетница — собираются из деталей на верстаке Create.",
       "Механизмы крутятся сами. А могут они стрелять?"),
      ("Gunsmith's Workshop", "A revolver, shotgun, gatling, nailgun and launcher — built from parts on a Create bench.",
       "Machines turn by themselves. Can they shoot?"))
    k("cgs_explosives", S, [CG + "frag_grenade", CG + "rocket*", CG + "tank_*"], CRAFT,
      ("Гранаты и ракеты", "Осколочная граната и ракеты для ракетницы. Не бросай под ноги.", "Если порох запереть в железо и бросить?"),
      ("Grenades and Rockets", "A frag grenade and rockets for the launcher. Do not throw it at your feet.", "What if powder is locked in iron and thrown?"))
    # --- Viva Core: средний и большой щит (задача 19) ---
    k("viva_shield_heavy", S, ["vivacore:shield_medium", "vivacore:shield_large"], BLOCK,
      ("Большие щиты", "Латунь и точный механизм раздвигают защиту с 3×3 до 5×5 чанков, а сталь и осколки эха — до 7×7. "
       "Но и вращения он ест больше.",
       "Малый щит уже не накрывает весь дом."),
      ("Heavy Shields", "Brass and a precision mechanism widen the protection from 3×3 to 5×5 chunks, steel and echo shards — to 7×7. "
       "It eats more rotation, too.",
       "The small shield no longer covers the whole home."))
    # задача 22, п. 5: снаряды Dragonworks — по рецепту стадия 4 (латунь, пушки CBC)
    k("dragonworks_shells", S, ["dragonworks:*fang_round", "dragonworks:*fang_shell", "dragonworks:incomplete_*"], CRAFT,
      ("Драконьи снаряды", "Пули и снаряды с драконьей кровью и чешуёй: огонь, лёд и молния летят туда, куда ты целишься.",
       "Кровь дракона обжигает даже в склянке. А если зарядить её в ствол?"),
      ("Dragon Shells", "Rounds and shells with dragon blood and scales: fire, ice and lightning fly where you aim.",
       "Dragon blood burns even in a flask. What if you load it into a barrel?"))
    # ===== задача 22, продолжение, п. A: ракету ОРИОНа сбивает только перехватчик. Стадия 4 — как автопушки и радары (19.12) =====
    k("interceptor", S, ["vivacore:interceptor_round"], CRAFT,
      ("Перехватчик", "Снаряд для автопушки с аметистом в носу: чует ракету и рвётся рядом с ней. Обычные снаряды её не остановят. "
       "Сбитая ракета не взрывается, а втыкается в землю — не подавай на неё сигнал.",
       "Ракета летит быстрее стрелы. Чем её достать?"),
      ("Interceptor", "An autocannon round with amethyst in its nose: it senses a missile and bursts beside it. Ordinary shells will not stop one. "
       "A downed missile does not explode, it sticks in the ground — do not power it.",
       "A missile flies faster than an arrow. What can reach it?"))
