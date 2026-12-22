# Типичный маршрут стадии для coverage.py (задача Г1): что реально делает команда из пяти человек.
# (уровень, шаг, предметы). must — без этого стадию не пройти или без этого не играют; usual — делает почти любая команда.
# Слово — предмет, который побывал в инвентаре (сырьё, добыча, то, что скрафтили); «!x» — блок или моб, которого увидели.
# Сюда не вписывать ничего «ради знания»: маршрут — мерка для знаний, а не наоборот.
ROUTES = {
    1: [
        ("must", "очнулись в отсеке, дорога за котом", "!vivacore:hull_panel !vivacore:cryo_capsule dirt !cow !sheep !chicken !pig"),
        ("must", "дерево", "oak_log oak_planks stick crafting_table oak_sapling apple"),
        ("must", "инструменты, камень, уголь", "wooden_pickaxe wooden_axe wooden_sword cobblestone stone_pickaxe stone_axe stone_sword "
                                               "furnace coal torch"),
        ("must", "еда и ночлег", "beef leather porkchop mutton chicken feather egg white_wool cooked_beef white_bed"),
        ("must", "первая ночь", "!zombie !skeleton !spider !creeper rotten_flesh bone string gunpowder bone_meal arrow"),
        ("must", "сундуки, дверь, стекло", "chest oak_door sand glass gravel flint"),
        ("usual", "деревня", "wheat_seeds wheat bread hay_block !composter !furnace !bell emerald potato carrot !villager !loom"),
        ("usual", "шахта без железа", "raw_copper copper_ingot andesite diorite granite cobbled_deepslate lapis_lazuli stone"),
        ("usual", "первый дом", "oak_slab oak_stairs oak_fence oak_fence_gate ladder oak_trapdoor oak_sign stone_bricks clay_ball"),
        ("usual", "вокруг дома", "dandelion poppy sugar_cane paper book charcoal birch_log spruce_log salmon cod bow fishing_rod"),
        ("usual", "эндермен ночью", "!enderman"),
        ("usual", "заказы старосты", "oak_boat leather_chestplate cooked_mutton cooked_porkchop"),
    ],
    2: [
        ("must", "железо", "raw_iron iron_ingot iron_nugget iron_pickaxe iron_sword iron_axe iron_shovel bucket water_bucket shield shears "
                           "iron_helmet iron_chestplate iron_leggings iron_boots"),
        ("must", "глубина, алмазы", "deepslate raw_gold gold_ingot redstone diamond lava_bucket obsidian diamond_pickaxe diamond_sword flint_and_steel redstone amethyst_shard"),
        ("must", "чары", "enchanting_table bookshelf lapis_lazuli anvil"),
        ("must", "Незер", "!nether_portal !ghast !zombified_piglin !piglin !magma_cube !blaze !wither_skeleton netherrack quartz glowstone_dust "
                          "blaze_rod blaze_powder nether_wart nether_bricks soul_sand magma_cream gold_nugget ender_pearl"),
        ("must", "приятный дом", "lantern iron_bars hopper smooth_stone flower_pot item_frame"),
        ("usual", "быт", "compass map crossbow golden_apple golden_carrot brewing_stand cauldron blast_furnace slime_ball"),
        ("usual", "красный камень и рельсы", "redstone_torch repeater piston rail minecart observer"),
        ("usual", "рюкзаки и склад", "sophisticatedbackpacks:backpack sophisticatedbackpacks:iron_backpack sophisticatedbackpacks:upgrade_base "
                                    "sophisticatedstorage:chest sophisticatedstorage:basic_tier_upgrade"),
        ("usual", "ферма и кухня", "farmersdelight:flint_knife farmersdelight:straw farmersdelight:cutting_board farmersdelight:cooking_pot "
                                   "farmersdelight:skillet brick farmersdelight:tomato farmersdelight:onion farmersdelight:cabbage milk_bucket sugar "
                                   "farmersdelight:canvas farmersdelight:rice"),
        ("usual", "мебель и уют", "handcrafted:oak_chair handcrafted:oak_table handcrafted:oak_cupboard supplementaries:flax supplementaries:rope"),
        ("usual", "звери вокруг", "!horse saddle !bee honeycomb honey_bottle !alexsmobs:bison !alexsmobs:grizzly_bear !alexsmobs:moose"),
        ("usual", "йети (сюжетное событие)", "!block_factorys_bosses:yeti block_factorys_bosses:ice_gauntlet"),
            ],
    3: [
        ("must", "андезит и вращение", "andesite create:andesite_alloy create:shaft create:cogwheel create:large_cogwheel create:water_wheel create:andesite_casing "
                                       "create:raw_zinc create:zinc_ingot create:wrench create:gearbox create:belt_connector dried_kelp"),
        ("must", "обработка", "create:millstone create:mechanical_press create:iron_sheet create:mechanical_mixer create:basin create:whisk "
                              "create:encased_fan create:propeller create:depot create:wheat_flour create:goggles create:golden_sheet "
                              "create:copper_sheet rubberworks:sapper rubberworks:rubber rubberworks:rubber_sheet"),
        ("must", "автодобыча", "create:mechanical_drill create:mechanical_saw create:mechanical_bearing create:mechanical_piston create:super_glue "
                               "create:linear_chassis create:piston_extension_pole create:mechanical_harvester"),
        ("must", "двадцать стержней Всполоха", "blaze_rod"),
        ("usual", "трубы, склад, посылки", "create:fluid_pipe create:mechanical_pump create:fluid_tank create:item_vault create:cardboard "
                                           "create:chute create:andesite_funnel create:packager create:rose_quartz create:polished_rose_quartz create:pulp "
                                           "create:transmitter create:redstone_link copper_block create:spout"),
        ("usual", "ветряк и отделка", "create:white_sail create:windmill_bearing create:industrial_iron_block create:framed_glass create:copycat_panel"),
        ("usual", "схемы в наградах", "create:empty_schematic create:schematicannon"),
        ("usual", "Незер всерьёз", "ancient_debris netherite_scrap netherite_ingot netherite_upgrade_smithing_template"),
        ("usual", "Край", "ender_eye end_stone chorus_fruit !ender_dragon !shulker shulker_shell elytra purpur_block dragon_breath !end_rod end_rod"),
        ("usual", "драконы", "!iceandfire:fire_dragon iceandfire:dragonbone iceandfire:dragonscales_red iceandfire:fire_dragon_blood "
                             "iceandfire:raw_silver iceandfire:silver_ingot iceandfire:manuscript !iceandfire:troll iceandfire:fire_dragon_flesh"),
        ("usual", "Эфир", "aether:holystone aether:ambrosium_shard aether:zanite_gemstone aether:skyroot_planks !aether:moa !aether:sheepuff"),
        ("usual", "ружья и малый щит", "vivacore:shield_small irons_artifice:blackpowder irons_artifice:simple_mechanical_components"),
        ("usual", "глубокие пещеры", "!alexscaves:vallumraptor !alexscaves:teletor"),
    ],
    4: [
        ("must", "латунь", "create:empty_blaze_burner create:blaze_burner create:brass_ingot create:brass_sheet create:brass_casing create:electron_tube "
                           "create:precision_mechanism create:deployer create:mechanical_crafter create:mechanical_arm create:steam_engine create:smart_chute"),
        ("must", "дробилка", "create:crushing_wheel create:crushed_raw_iron create:cinder_flour create:blaze_cake create:powdered_obsidian"),
        ("must", "корабль", "simulated:physics_assembler end_stone aeronautics:end_stone_powder aeronautics:levitite aeronautics:adjustable_burner "
                            "aeronautics:white_envelope aeronautics:propeller_bearing aeronautics:andesite_propeller simulated:steering_wheel "
                            "simulated:spring simulated:swivel_bearing simulated:navigation_table simulated:gyroscopic_mechanism"),
        ("must", "армия ОРИОНа и заражение", "!vivacore:scout_drone !vivacore:infantry_light !spore:inf_human !spore:knight !spore:proto "
                                             "spore:mutated_fiber spore:mutated_heart"),
        ("must", "оборона", "createbigcannons:cast_iron_ingot createbigcannons:cast_iron_block createbigcannons:cannon_mount "
                            "vivacore:shield_medium"),
        ("must", "пусковой комплекс", "iceandfire:fire_dragon_heart iceandfire:ice_dragon_heart iceandfire:lightning_dragon_heart create:sturdy_sheet "
                                      "create_radar:radar_bearing create_radar:radar_receiver_block createbigcannons:packed_guncotton "
                                      "createbigcannons:he_shell vivacore:servo vivacore:combat_chip"),
        ("usual", "поезда", "create:track create:railway_casing create:track_station create:schedule create:controls"),
        ("usual", "нефть и ток", "clock createdieselgenerators:oil_scanner createdieselgenerators:pumpjack_bearing createdieselgenerators:engine_piston "
                                 "createdieselgenerators:diesel_engine createaddition:copper_spool createaddition:iron_rod createaddition:electric_motor "
                                 "createaddition:capacitor"),
        ("usual", "импланты", "create:black_seat create:brass_hand chromeware:surgery_chair spyglass chromeware:kiroshi_optics"),
        ("usual", "оружие и радио", "cgs:steel_ingot cgs:steel_sheet cgs:revolver simpleradio:copper_wire simpleradio:antenna simpleradio:radiosmither "
                                    "simpleradio:speaker_module simpleradio:receiving_module"),
        ("usual", "кухня с горелкой", "cocoa_beans create:bar_of_chocolate create:builders_tea"),
        ("usual", "компьютер на базе", "glass_pane computercraft:computer_normal computercraft:computer_advanced"),
        ("usual", "колёса и руль", "offroad:wheel_mount offroad:tire create_high_seas:white_sail create_high_seas:rudder"),
        ("usual", "ранец мастера", "create_sa:heat_engine create_sa:steam_engine create:encased_fan create_sa:brass_jetpack_chestplate"),
    ],
    5: [
        ("must", "атом и ракета", "createnuclear:raw_uranium createnuclear:lead_ingot createnuclear:steel_ingot createnuclear:raw_thorium"),
        ("usual", "реактор", "createnuclear:coal_dust createnuclear:graphene createnuclear:graphite_rod campfire createnuclear:enriching_campfire "
                             "createnuclear:reactor_casing createnuclear:reinforced_glass createnuclear:nitrate"),
        ("usual", "скафандр, ракета, Луна", "northstar:telescope amethyst_shard northstar:amethyst_crystal northstar:raw_titanium_ore northstar:titanium_ingot "
                                            "northstar:titanium_sheet northstar:circuit northstar:durable_fabric northstar:hardened_precision_mechanism "
                                            "northstar:oxygen_separator tinted_glass northstar:moon_stone"),
    ],
}
