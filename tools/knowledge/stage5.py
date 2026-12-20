# Стадия 5 «Озарение»: атом (Create Nuclear), ионные двигатели, нетерсталь и вершина имплантов — цели для больших
# заводов перед космосом («04 Этап 2 — Космос»: уран, сжатые блоки). Космос (Cosmonautics / Northstar) ещё не в сборке.
import sys

g = sys.modules["__main__"]
CRAFT, BLOCK, FIND, ANY, MOB = g.CRAFT, g.BLOCK, g.FIND, g.ANY, g.MOB


def recipe(*ids):  # узнаётся по ингредиентам именно этих рецептов — ключ группы, а не любая мелочь из неё
    return [{"type": "ingredients", "recipe": r} for r in ids]


def take(*ids):  # подобрать именно эти предметы
    return [{"type": "pickup", "item": i} for i in ids]


def build(b, S):
    k = b.k
    k("uranium", S, ["createnuclear:uranium_ore", "createnuclear:deepslate_uranium_ore", "createnuclear:raw_uranium",
                     "createnuclear:raw_uranium_block", "createnuclear:uranium_powder", "create:crushed_raw_uranium",
                     "createnuclear:uranium_bucket"],
      take("createnuclear:raw_uranium", "createnuclear:uranium_ore", "createnuclear:deepslate_uranium_ore", "createnuclear:uranium_powder"),
      ("Уран", "Зеленоватая руда, от которой теплеет в руке. Сила звезды — и яд для того, кто рядом.",
       "В глубине светится камень, и рядом с ним першит в горле."),
      ("Uranium", "A greenish ore that warms the hand. The power of a star — and poison for whoever is near.",
       "Deep down a stone glows, and your throat itches near it."))
    k("lead_metal", S, ["createnuclear:lead_*", "create:crushed_raw_lead", "createnuclear:deepslate_lead_ore", "createnuclear:raw_lead", "createnuclear:raw_lead_block"],
      take("createnuclear:raw_lead", "createnuclear:lead_ore", "createnuclear:deepslate_lead_ore", "createnuclear:lead_ingot"),
      ("Свинец", "Мягкий тяжёлый металл: лучшая стена между тобой и излучением.", "Чем закрыться от того, что не видно?"),
      ("Lead", "A soft heavy metal: the best wall between you and radiation.", "How do you shield yourself from what you cannot see?"))
    k("thorium", S, ["createnuclear:thorium_*", "createnuclear:*thorium_ore", "createnuclear:raw_thorium", "createnuclear:raw_thorium_block"],
      take("createnuclear:raw_thorium", "createnuclear:thorium_ingot", "createnuclear:thorium_ore", "createnuclear:deepslate_thorium_ore"),
      ("Торий", "Спокойнее урана, но тоже горит в реакторе.", "Рядом с ураном лежит ещё одна тёмная руда."),
      ("Thorium", "Calmer than uranium, but it also burns in a reactor.", "Next to the uranium lies another dark ore."),
      exclude=["createnuclear:thorium_rod"])
    k("steel", S, ["createnuclear:steel_ingot", "createnuclear:steel_nugget", "createnuclear:steel_block"],
      recipe("createnuclear:mixing/steel")
      + take("createnuclear:steel_ingot"),
      ("Сталь", "Железо с углём под сильным жаром: крепче железа и держит давление реактора.", "Железо гнётся под таким давлением."),
      ("Steel", "Iron with coal under great heat: tougher than iron, it holds a reactor's pressure.", "Iron bends under such pressure."))
    k("nitrate", S, ["createnuclear:nitrate", "createnuclear:nitrate_ore", "createnuclear:deepslate_nitrate_ore",
                     "createnuclear:nitrogen_concentrate", "createnuclear:cooled_nitrogen_concentrate", "createnuclear:nitrogen_bucket"],
      take("createnuclear:nitrate", "createnuclear:nitrogen_concentrate"),
      ("Азот", "Селитра из глубин, сгущённая и охлаждённая, — жидкий холод для реактора.", "Белая соль в камне. Для чего она?"),
      ("Nitrogen", "Saltpetre from the depths, concentrated and chilled — liquid cold for the reactor.", "White salt in the stone. What is it for?"))
    k("graphene", S, ["createnuclear:graphene", "createnuclear:graphite_rod", "createnuclear:reinforced_glass", "createnuclear:reinforced_glass_bottle"],
      recipe("createnuclear:pressing/graphene")
      + take("createnuclear:graphene"),
      ("Графит и графен", "Угольная пыль под прессом: стержни, которые гасят реакцию, и стекло, которое не бьётся.",
       "Уголь бывает не только топливом."),
      ("Graphite and Graphene", "Coal dust under a press: rods that dampen the reaction, and glass that does not break.",
       "Coal is not only fuel."))
    k("anti_radiation", S, ["createnuclear:*_cloth", "createnuclear:*anti_radiation*"],
      recipe("createnuclear:crafting/items/armors/default_anti_radiation_chestplate", "createnuclear:crafting/items/armors/default_anti_radiation_helmet")
      + [{"type": "look_player"}],
      ("Защитный костюм", "Свинцовая ткань с головы до ног. Без него к реактору не подходи.", "Рядом с ураном кожа горит."),
      ("Hazmat Suit", "Lead cloth from head to toe. Without it, stay away from the reactor.", "Near uranium your skin burns."))
    k("enrichment", S, ["createnuclear:enriching_campfire", "createnuclear:enriched_soul_soil", "createnuclear:yellowcake",
                        "createnuclear:enriched_yellowcake"], BLOCK,
      ("Обогащение", "Жёлтый кек из урана, прожаренный в обогащающем огне, — топливо для стержней.",
       "Урана много, но горит он плохо."),
      ("Enrichment", "Yellowcake from uranium, baked in an enriching fire — fuel for the rods.", "Plenty of uranium, but it burns poorly."))
    k("reactor", S, ["createnuclear:reactor_*", "createnuclear:uranium_rod", "createnuclear:thorium_rod"],
      recipe("createnuclear:mechanical_crafting/reactor_frame", "createnuclear:mechanical_crafting/reactor_core")
      + [{"type": "look"}],
      ("Реактор", "Каркас, корпус, ядро и стержни: столько силы, сколько не даст ни пар, ни дизель. Ошибёшься — останется кратер.",
       "Обогащённый уран греет сам. Если собрать его много…"),
      ("Reactor", "Frame, casing, core and rods: more power than steam or diesel can give. Get it wrong and a crater remains.",
       "Enriched uranium heats by itself. If you gather a lot of it…"),
      entities=["createnuclear:nuclear_explosion"],
      exclude=["createnuclear:reactor_casing"])
    k("irradiation", S, ["createnuclear:biome_irradiation_extractor"], ANY + [{"type": "look"}],
      ("Облучённая земля", "Там, где реактор взорвался, звери меняются, а земля светится. Её можно вычистить.",
       "У этой коровы светятся глаза."),
      ("Irradiated Land", "Where a reactor blew up, beasts change and the ground glows. It can be cleansed.", "This cow's eyes are glowing."),
      entities=["createnuclear:irradiated_cow", "createnuclear:irradiated_chicken", "createnuclear:irradiated_wolf",
                "createnuclear:irradiated_cat"])
    k("ion_thrusters", S, ["createpropulsion:ion_thruster", "createpropulsion:vector_thruster", "create_flight_control:smart_vector_ion_thruster*"],
      CRAFT,
      ("Ионный двигатель", "Тяга без топлива — только ток. Слабая, но бесконечная: двигатель для пути за небо.",
       "Топливо кончается. А путь, который ты задумал, длинный."),
      ("Ion Thruster", "Thrust without fuel — only current. Weak, but endless: an engine for the way beyond the sky.",
       "Fuel runs out. And the journey you have in mind is long."))
    k("nethersteel", S, ["createbigcannons:*nethersteel*", "cbc_at:*nethersteel*"], CRAFT,
      ("Нетерсталь", "Сталь с незеритом: стволы, которые выдерживают самый тяжёлый заряд.", "Стальной ствол треснул от заряда."),
      ("Nethersteel", "Steel with netherite: barrels that withstand the heaviest charge.", "The steel barrel cracked from the charge."))
    k("apogee", S, ["chromeware:sandevistan_apogee", "chromeware:quickhack_*_t5", "chromeware:quickhack_blackwall_gateway",
                    "chromeware:quickhack_system_collapse", "chromeware:quickhack_suicide", "chromeware:quickhack_cyberpsychosis"], CRAFT,
      ("За Чёрным заслоном", "Взломы, после которых человек не встаёт, и Сандевистан, который почти останавливает время.",
       "Импланты врага открыты, как книга. Как далеко ты готов зайти?"),
      ("Beyond the Blackwall", "Hacks after which a person does not get up, and a Sandevistan that nearly stops time.",
       "The enemy's implants lie open like a book. How far are you willing to go?"))
    k("northstar_telescope", S, ["northstar:telescope", "northstar:astronomy_table", "northstar:space_atlas", "northstar:astronomical_reading"],
      recipe("northstar:crafting/telescope")
      + [{"type": "look"}],
      ("Телескоп", "Направь его ночью на светлую точку и запиши увиденное. Из записей складывается атлас, а в атласе — дорога.",
       "Одни огни на небе мигают. Другие светят ровно."),
      ("Telescope", "Point it at a bright dot at night and write down what you see. The notes make an atlas, and in the atlas there is a road.",
       "Some lights in the sky flicker. Others shine steadily."))
    k("northstar_circuits", S, ["northstar:*circuit", "northstar:circuit_engraver", "northstar:computer_rack", "northstar:targeting_computer",
        "northstar:unfinished_targeting_computer", "northstar:hardened_precision_mechanism", "northstar:incomplete_hardened_precision_mechanism"],
      recipe("northstar:mechanical_crafting/circuit_engraver")
      + take("northstar:circuit", "northstar:advanced_circuit", "northstar:hardened_precision_mechanism")
      + [{"type": "look"}],
      ("Машина, которая считает", "Гравёр режет узор на кристалле, и выходит схема. Из схем — вычислитель, который доведёт ракету туда, куда не дотянется глаз.",
       "До Луны не дойти на глаз. Кто посчитает дорогу?"),
      ("A Machine That Counts", "An engraver cuts a pattern into crystal, and you get a circuit. Circuits make a computer that guides a rocket farther than the eye can see.",
       "You cannot reach the Moon by eye. Who will work out the way?"))
    # урановая отделка chisel_chipped_integration — у её блоков нет рецепта без Chisel (его в сборке нет): знания нет
    # ===== задача 22, п. 5: космос — Create: Northstar Redux и CN Bridge (решение Батыра 18.12: космос — Northstar) =====
    N = "northstar:"
    k("northstar_rocketry", S, ["northstar:rocket_*", "northstar:auto_lander", "northstar:interplanetary_navigator", "northstar:return_ticket", "northstar:combustion_engine"],
      recipe("northstar:crafting/rocket_combustion_chamber", "northstar:mechanical_crafting/rocket_station")
      + [{"type": "look"}],
      ("Ракета", "Камера сгорания, двигатели, пульт и станция сборки. Ракета складывается из блоков, как любая машина, и летит туда, куда смотрел телескоп.",
       "Луна видна каждую ночь. Как до неё долететь?"),
      ("Rocket", "A combustion chamber, engines, controls and a station. A rocket is built from blocks like any machine, and it flies where the telescope was pointing.",
       "The Moon is there every night. How do you fly to it?"))
    k("northstar_life_support", S, ["northstar:*space_suit*"],
      recipe("northstar:crafting/iron_space_suit_chestpiece", "northstar:crafting/iron_space_suit_leggings")
      + [{"type": "look_player"}],
      ("Скафандр", "Прочная ткань, железо и баллон за спиной. Без него за краем неба не прожить и минуты: там нет воздуха, а холод режет.",
       "За краем неба нечем дышать. Как взять воздух с собой?"),
      ("Space Suit", "Durable fabric, iron and a tank on your back. Without it you cannot last a minute past the edge of the sky: there is no air, and the cold cuts.",
       "There is nothing to breathe past the edge of the sky. How do you bring air along?"))
    k("northstar_air", S, ["northstar:oxygen_sealer", "northstar:oxygen_filler", "northstar:oxygen_detector", "northstar:temperature_regulator",
        "northstar:atmospheric_concentrator", "northstar:electrolysis_machine", "northstar:solar_panel", "northstar:ice_box",
        "northstar:large_fan", "northstar:liquid_oxygen_bucket", "northstar:oxygen_bucket", "northstar:hydrogen_bucket",
        "northstar:liquid_hydrogen_bucket", "northstar:methane_bucket", "northstar:titanium_space_door"],
      recipe("northstar:mechanical_crafting/oxygen_sealer", "northstar:mechanical_crafting/electrolysis_machine",
             "northstar:mechanical_crafting/solar_panel")
      + [{"type": "look"}],
      ("Дом без неба", "Машина наполняет комнату воздухом и держит тепло, солнечная панель её питает. Дверь закрывай за собой.",
       "В скафандре можно ходить. А снять его и выспаться?"),
      ("A Home Without Sky", "A machine fills the room with air and keeps it warm, a solar panel feeds it. Close the door behind you.",
       "You can walk in a space suit. How about taking it off to sleep?"))
    k("northstar_metals", S, ["northstar:titanium_ingot", "northstar:titanium_nugget", "northstar:titanium_block", "northstar:titanium_sheet",
        "northstar:incomplete_titanium_ingot", "northstar:rutile_concentrate", "northstar:titanium_tetrachloride_bucket",
        "northstar:sodium_catalyst", "northstar:tungsten_ingot", "northstar:tungsten_nugget", "northstar:tungsten_block",
        "northstar:tungsten_sheet", "northstar:crushed_raw_tungsten", "northstar:martian_steel_ingot", "northstar:martian_steel_block",
        "northstar:martian_steel_sheet", "northstar:martian_steel_helmet", "northstar:martian_steel_chestplate",
        "northstar:martian_steel_leggings", "northstar:martian_steel_boots", "northstar:martian_pickaxe", "northstar:martian_axe",
        "northstar:martian_shovel", "northstar:martian_hoe", "northstar:martian_sword", "northstar:lunar_sapphire_*",
        "northstar:polished_lunar_sapphire"],
      take("northstar:titanium_ingot", "northstar:tungsten_ingot", "northstar:martian_steel_ingot", "northstar:rutile_concentrate"),
      ("Титан и вольфрам", "Титан лёгкий и держит давление, вольфрам не плавится в пламени двигателя. А марсианская сталь твёрже всего, что есть внизу.",
       "Железный корпус сомнёт ещё на взлёте."),
      ("Titanium and Tungsten", "Titanium is light and holds pressure, tungsten does not melt in an engine's flame. And Martian steel is harder than anything below.",
       "An iron hull would crumple at takeoff."))
    k("northstar_planets", S, ["northstar:raw_*", "northstar:*_ore", "northstar:moon_stone", "northstar:moon_deep_stone", "northstar:moon_sand", "northstar:mars_stone",
        "northstar:mars_deep_stone", "northstar:mars_sand", "northstar:mars_soil", "northstar:mars_gravel", "northstar:venus_stone",
        "northstar:venus_deep_stone", "northstar:venus_gravel", "northstar:volcanic_rock", "northstar:volcanic_ash", "northstar:mercury_stone",
        "northstar:mercury_deep_stone", "northstar:martian_strawberry"],
      take("northstar:moon_stone", "northstar:moon_sand", "northstar:mars_stone", "northstar:mars_soil", "northstar:venus_stone",
           "northstar:mercury_stone")
      + [{"type": "look"}],
      ("Другие миры", "Луна, Марс, Венера, Меркурий: у каждого свой камень, свои руды и свои жители. Не все они рады гостям.",
       "Камень под ногами серый и лёгкий. Что в нём?"),
      ("Other Worlds", "The Moon, Mars, Venus, Mercury: each has its own stone, its own ores and its own dwellers. Not all of them like guests.",
       "The stone underfoot is grey and light. What is in it?"),
      entities=["northstar:frozen_zombie", "northstar:mars_cobra", "northstar:mars_moth", "northstar:mars_toad", "northstar:mars_worm", "northstar:mercury_raptor", "northstar:mercury_roach", "northstar:mercury_tortoise", "northstar:moon_eel", "northstar:moon_lunargrade", "northstar:moon_snail", "northstar:venus_mimic", "northstar:venus_scorpion", "northstar:venus_stone_bull", "northstar:venus_vulture"],
      exclude=["northstar:raw_ice_cream_cone"])
    k("cnbridge", S, ["cnbridge:dimensional_drive", "cnbridge:telemetry_reader", "cnbridge:altitude_sensor", "cnbridge:gyroscope",
                      "cnbridge:thruster"], BLOCK,
      ("Корабль за край неба", "Привод переносит за край неба весь корабль, с палубой, печкой и теми, кто на борту. Гироскоп держит его ровно.",
       "Дирижабль упирается в потолок неба. А если пробить?"),
      ("Ship Past the Sky", "The drive carries the whole ship past the edge of the sky, with its deck, its furnace and everyone aboard. A gyroscope keeps it level.",
       "The airship hits the ceiling of the sky. What if you break through?"))
