# Стадии модов и предметов без знания — значение по умолчанию knowledge.itemStages (VivaConfig).
# gen.py сверяет с ним знания и печатает список для VivaConfig; менять здесь, потом — в VivaConfig (gen.py скажет,
# если они разошлись).

P, S, U, O = "pervye_shagi", "samosoznanie", "ponimanie", "ozarenie"

# Alex's Caves: предметы токсичных пещер (стадия 4) — по реестру полной сборки, задача 19
TOXIC = ("radrock", "radrock_slab", "radrock_stairs", "radrock_wall", "radrock_bricks", "radrock_brick_slab", "radrock_brick_stairs",
         "radrock_brick_wall", "radrock_chiseled", "radrock_uranium_ore", "acidic_radrock", "uranium", "uranium_shard",
         "uranium_rod", "block_of_uranium", "acid_bucket", "hazmat_mask", "hazmat_chestplate", "hazmat_leggings", "hazmat_boots",
         "hazmat_block", "hazmat_warning_block", "hazmat_skull_block", "nuclear_bomb", "nuclear_furnace", "nuclear_furnace_component",
         "nuclear_siren", "fissile_core", "radon_bottle", "radgill", "radgill_bucket", "cooked_radgill", "toxic_paste",
         "unrefined_waste", "waste_drum", "green_soylent", "remote_detonator", "raygun", "tremorzilla_egg", "sulfur",
         "sulfur_bud_small", "sulfur_bud_medium", "sulfur_bud_large", "sulfur_cluster", "spelunkie")

IAF_TERRAIN = ("chared_dirt", "chared_grass", "chared_stone", "chared_cobblestone", "chared_gravel", "chared_dirt_path", "ash",
               "frozen_dirt", "frozen_grass", "frozen_stone", "frozen_cobblestone", "frozen_gravel", "frozen_dirt_path",
               "frozen_splinters", "dragon_ice", "dragon_ice_spikes", "crackled_dirt", "crackled_grass", "crackled_stone",
               "crackled_cobblestone", "crackled_gravel", "crackled_dirt_path", "burnt_torch")

LINES = [
    # задача 22, п. 5: драконы и Эфир — стадия 3, космос Northstar — стадия 5 (до неё закрыто)
    *[f"{m}={S}" for m in ("iceandfire", "dragonworks", "aether", "deep_aether", "aether_villages")],
    *[f"{m}={O}" for m in ("northstar", "cnbridge")],
    # земля после драконьего огня, льда и грозы — как обычная земля, со стадии 1 (дракон может прилететь в первый день)
    *[f"iceandfire:{i}=rozhdenie" for i in IAF_TERRAIN],
    # стадия 1: открыто сразу, хоть префикс и общий (aero* — стадия 4)
    "aeroclaims=rozhdenie",
    # монеты платит Жива и деревня, автомат магазина ставит оператор — раньше, чем игроки соберут свой
    *[f"numismatics:{i}=rozhdenie" for i in ("creative_vendor", "spur", "bevel", "sprocket", "cog", "crown", "sun")],
    # природные блоки, у которых есть ванильный тип рецепта из модов (камнерез Bits 'n' Bobs) — без строки стадия по
    # рецепту подняла бы их до Create
    *[f"minecraft:{i}=rozhdenie" for i in ("calcite", "basalt", "smooth_basalt")],
    # стадия 2 — железо и алмазы (решение 15.12)
    *[f"minecraft:{i}={P}" for i in ("iron_ingot", "raw_iron", "iron_nugget", "iron_block", "raw_iron_block", "iron_ore",
                                     "deepslate_iron_ore", "diamond", "diamond_block", "diamond_ore", "deepslate_diamond_ore",
                                     "mace", "heavy_core")],
    # стадия 2 — простые моды еды, стройки, уюта и хранения
    *[f"{m}={P}" for m in ("farmersdelight", "rusticdelight", "supplementaries", "suppsquared", "amendments", "handcrafted",
                           "comforts", "chipped", "chisel_chipped_integration", "connectedglass", "simplylight",
                           "sophisticatedbackpacks", "sophisticatedstorage", "sophisticatedcore", "constructionwand",
                           "explorerscompass", "naturescompass", "tinyredstone", "simplest_paxels", "trashcans",
                           "immersive_paintings", "dummmmmmy", "simple_trowel", "measurements")],
    # стадия 2 — моды уюта Батыра 17.12 (задача 22): вино, отвары, кладовая, праздники, зима, казино.
    # DragN's Livestock — без строки: его звери заменяют ванильных, мясо, молоко и яйца нужны с первой стадии
    *[f"{m}={P}" for m in ("vinery", "herbalbrews", "pantry", "mcwholidays", "fairylights", "snowyspirit", "winteroverhaul",
                           "jackpot")],
    # стадия 2 — новые моды задачи 19: боссы, Незер, звери, медь
    *[f"{m}={P}" for m in ("block_factorys_bosses", "luminous_nether", "alexsmobs", "copperoverthrow")],
    # Alex's Mobs: Край — стадия 3 (Край открыт с 3)
    *[f"alexsmobs:{i}=samosoznanie" for i in ("void_worm_beak", "void_worm_eye", "void_worm_mandible", "void_worm_effigy",
                                               "dimensional_carver", "shattered_dimensional_carver", "mysterious_worm", "spectre_sail",
                                               "enderiophage_rocket", "ender_residue", "cosmic_cod", "cosmic_cod_bucket", "endolocator",
                                               "chorus_on_a_stick", "end_pirate_anchor", "end_pirate_anchor_winch", "end_pirate_door",
                                               "end_pirate_flag", "end_pirate_ship_wheel", "end_pirate_trapdoor")],
    # стадия 2 — Drawn Magic: книгу и само колдовство закрывает знание «Дружба — это магия» (задача 24)
    "glyphcast=" + P,
    # стадия 3 — Alex's Caves (подземные миры), кроме токсичных пещер (ниже, стадия 4)
    "alexscaves=samosoznanie",
    # стадия 3 — Create и его дополнения
    "create*=samosoznanie",
    *[f"{m}={S}" for m in ("copycats", "bits_n_bobs", "bits_n_tracks", "bellsandwhistles", "dndecor", "dndesires", "gnkinetics",
                           "sliceanddice", "escalated", "mechanical_botany", "rubberworks", "irons_artifice", "creatorsword",
                           "extra_gauges", "azimuth", "deployer", "copycatplusadditions")],
    # стадия 4 — латунь и всё после
    *[f"create:{i}={U}" for i in ("brass_ingot", "brass_nugget", "brass_sheet", "brass_block", "brass_casing", "brass_hand",
                                  "electron_tube", "precision_mechanism", "mechanical_arm", "mechanical_crafter", "deployer",
                                  "blaze_burner", "empty_blaze_burner", "blaze_cake", "blaze_cake_base", "steam_engine")],
    *[f"{m}={U}" for m in ("create_aeronautics*", "aeronautics*", "simulated*", "aero*", "immersive_aircraft", "create_new_age",
                           "createdieselgenerators", "petrochem", "powergrid", "electroenergetics", "createaddition",
                           "createpropulsion", "create_submarine", "create_abyss", "create_high_seas", "createornithopterglider",
                           "createrailwaysnavigator", "create_train_parts", "drivebywire*", "cgs",
                           "railways", "numismatics", "computercraft", "ccsconnector", "simpleradio", "createbigcannons", "ntgl", "cbc_at",
                           "cbcatfix", "cbc_cryo_cannon", "chromeware", "spore", "sporeinquisition", "sophisticatedairtank",
                           "coastersengineered", "tracks", "offroad", "offroadstepup", "create_lnl", "hotstuff", "compactflap",
                           "dashpanels", "drivebysable", "vsfluidlink", "sable_schematic_api", "synaxis", "let_it_walk",
                           "sinfyukesmod", "cmpackagepipebomb", "cmparallelpipes", "hostile_skies", "sable_player_ragdoll",
                           "linearbearing", "kineticgrip", "buildinggadgets2", "create_mob_spawners", "create_sa", "create_radar",
                           "create_flight_control", "createthrusters", "create_hypertube", "create_mobile_packages",
                           "create_tweaked_controllers", "createtransmission", "create_pattern_schematics", "createshufflefilter",
                           "sim_copycats", "tentaworks")],
    # стадия 4 — токсичные пещеры Alex's Caves: уран, кислота, ядерное (задача 19)
    *[f"alexscaves:{i}={U}" for i in TOXIC],
    # стадия 5 — атом
    f"createnuclear={O}",
]

NUM = {"rozhdenie": 1, P: 2, S: 3, U: 4, O: 5}


def parse():
    exact, prefix = {}, {}
    for line in LINES:
        what, st = line.rsplit("=", 1)
        (prefix if what.endswith("*") else exact)[what.rstrip("*")] = NUM[st]
    return exact, prefix


def stage_of(rid, exact=None, prefix=None):
    """Как ItemStages.configStage: точная строка → строка мода → самое длинное начало → 1."""
    if exact is None:
        exact, prefix = parse()
    if rid in exact:
        return exact[rid]
    ns = rid.split(":", 1)[0]
    if ns in exact:
        return exact[ns]
    best = None
    for p, s in prefix.items():
        if ns.startswith(p) and (best is None or len(p) > len(best[0])):
            best = (p, s)
    return best[1] if best else 1


def ns_stage(ns):
    return stage_of(ns + ":x")
