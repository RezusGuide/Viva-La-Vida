# Стадия 5 «Озарение»: атом (Create Nuclear), ионные двигатели, нетерсталь и вершина имплантов — цели для больших
# заводов перед космосом («04 Этап 2 — Космос»: уран, сжатые блоки). Космос (Cosmonautics / Northstar) ещё не в сборке.
import sys

g = sys.modules["__main__"]
CRAFT, BLOCK, FIND, ANY, MOB = g.CRAFT, g.BLOCK, g.FIND, g.ANY, g.MOB


def build(b, S):
    k = b.k
    k("uranium", S, ["createnuclear:uranium_ore", "createnuclear:deepslate_uranium_ore", "createnuclear:raw_uranium",
                     "createnuclear:raw_uranium_block", "createnuclear:uranium_powder", "create:crushed_raw_uranium",
                     "createnuclear:uranium_bucket"], ANY,
      ("Уран", "Зеленоватая руда, от которой теплеет в руке. Сила звезды — и яд для того, кто рядом.",
       "В глубине светится камень, и рядом с ним першит в горле."),
      ("Uranium", "A greenish ore that warms the hand. The power of a star — and poison for whoever is near.",
       "Deep down a stone glows, and your throat itches near it."))
    k("lead_metal", S, ["createnuclear:lead_*", "create:crushed_raw_lead", "createnuclear:deepslate_lead_ore", "createnuclear:raw_lead", "createnuclear:raw_lead_block"], ANY,
      ("Свинец", "Мягкий тяжёлый металл: лучшая стена между тобой и излучением.", "Чем закрыться от того, что не видно?"),
      ("Lead", "A soft heavy metal: the best wall between you and radiation.", "How do you shield yourself from what you cannot see?"))
    k("thorium", S, ["createnuclear:thorium_*", "createnuclear:*thorium_ore", "createnuclear:raw_thorium", "createnuclear:raw_thorium_block"], ANY,
      ("Торий", "Спокойнее урана, но тоже горит в реакторе.", "Рядом с ураном лежит ещё одна тёмная руда."),
      ("Thorium", "Calmer than uranium, but it also burns in a reactor.", "Next to the uranium lies another dark ore."),
      exclude=("createnuclear:thorium_rod",))
    k("steel", S, ["createnuclear:steel_ingot", "createnuclear:steel_nugget", "createnuclear:steel_block"], CRAFT,
      ("Сталь", "Железо с углём под сильным жаром: крепче железа и держит давление реактора.", "Железо гнётся под таким давлением."),
      ("Steel", "Iron with coal under great heat: tougher than iron, it holds a reactor's pressure.", "Iron bends under such pressure."))
    k("nitrate", S, ["createnuclear:nitrate", "createnuclear:nitrate_ore", "createnuclear:deepslate_nitrate_ore",
                     "createnuclear:nitrogen_concentrate", "createnuclear:cooled_nitrogen_concentrate", "createnuclear:nitrogen_bucket"], ANY,
      ("Азот", "Селитра из глубин, сгущённая и охлаждённая, — жидкий холод для реактора.", "Белая соль в камне. Для чего она?"),
      ("Nitrogen", "Saltpetre from the depths, concentrated and chilled — liquid cold for the reactor.", "White salt in the stone. What is it for?"))
    k("graphene", S, ["createnuclear:coal_dust", "createnuclear:graphene", "createnuclear:graphite_rod", "createnuclear:reinforced_glass",
                      "createnuclear:reinforced_glass_bottle"], CRAFT,
      ("Графит и графен", "Угольная пыль под прессом: стержни, которые гасят реакцию, и стекло, которое не бьётся.",
       "Уголь бывает не только топливом."),
      ("Graphite and Graphene", "Coal dust under a press: rods that dampen the reaction, and glass that does not break.",
       "Coal is not only fuel."))
    k("anti_radiation", S, ["createnuclear:*_cloth", "createnuclear:*anti_radiation*"], CRAFT,
      ("Защитный костюм", "Свинцовая ткань с головы до ног. Без него к реактору не подходи.", "Рядом с ураном кожа горит."),
      ("Hazmat Suit", "Lead cloth from head to toe. Without it, stay away from the reactor.", "Near uranium your skin burns."))
    k("enrichment", S, ["createnuclear:enriching_campfire", "createnuclear:enriched_soul_soil", "createnuclear:yellowcake",
                        "createnuclear:enriched_yellowcake"], BLOCK,
      ("Обогащение", "Жёлтый кек из урана, прожаренный в обогащающем огне, — топливо для стержней.",
       "Урана много, но горит он плохо."),
      ("Enrichment", "Yellowcake from uranium, baked in an enriching fire — fuel for the rods.", "Plenty of uranium, but it burns poorly."))
    k("reactor", S, ["createnuclear:reactor_*", "createnuclear:uranium_rod", "createnuclear:thorium_rod"], BLOCK,
      ("Реактор", "Каркас, корпус, ядро и стержни: столько силы, сколько не даст ни пар, ни дизель. Ошибёшься — останется кратер.",
       "Обогащённый уран греет сам. Если собрать его много…"),
      ("Reactor", "Frame, casing, core and rods: more power than steam or diesel can give. Get it wrong and a crater remains.",
       "Enriched uranium heats by itself. If you gather a lot of it…"),
      entities=["createnuclear:nuclear_explosion"])
    k("irradiation", S, ["createnuclear:biome_irradiation_extractor"], ANY + [{"type": "look"}],
      ("Облучённая земля", "Там, где реактор взорвался, звери меняются, а земля светится. Её можно вычистить.",
       "У этой коровы светятся глаза."),
      ("Irradiated Land", "Where a reactor blew up, beasts change and the ground glows. It can be cleansed.", "This cow's eyes are glowing."),
      entities=["createnuclear:irradiated_cow", "createnuclear:irradiated_chicken", "createnuclear:irradiated_wolf",
                "createnuclear:irradiated_cat"])
    k("autunite", S, ["createnuclear:*autunite*"], ANY,
      ("Отенит", "Жёлто-зелёный камень с примесью урана: красив, но держи его подальше от спальни.",
       "Камень вокруг урановой жилы тоже странного цвета."),
      ("Autunite", "A yellow-green stone laced with uranium: pretty, but keep it away from the bedroom.",
       "The stone around the uranium vein is an odd colour too."))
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
    # урановая отделка chisel_chipped_integration — у её блоков нет рецепта без Chisel (его в сборке нет): знания нет
