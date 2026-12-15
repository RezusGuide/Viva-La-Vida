# Стадии модов и предметов без знания — значение по умолчанию knowledge.itemStages (VivaConfig).
# gen.py сверяет с ним знания и печатает список для VivaConfig; менять здесь, потом — в VivaConfig (gen.py скажет,
# если они разошлись).

P, S, U, O = "pervye_shagi", "samosoznanie", "ponimanie", "ozarenie"

LINES = [
    # стадия 1: открыто сразу, хоть префикс и общий (aero* — стадия 4)
    "aeroclaims=rozhdenie",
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
                           "explorerscompass", "naturescompass", "torchmaster", "tinyredstone", "simplest_paxels", "trashcans",
                           "immersive_paintings", "dummmmmmy", "simple_trowel", "measurements")],
    # стадия 3 — Create и его дополнения
    "create*=samosoznanie",
    *[f"{m}={S}" for m in ("copycats", "bits_n_bobs", "bits_n_tracks", "bellsandwhistles", "dndecor", "dndesires", "gnkinetics",
                           "sliceanddice", "escalated", "mechanical_botany", "rubberworks", "irons_arms_n_artifice", "creatorsword",
                           "extra_gauges", "azimuth", "deployer", "copycatplusadditions")],
    # стадия 4 — латунь и всё после
    *[f"create:{i}={U}" for i in ("brass_ingot", "brass_nugget", "brass_sheet", "brass_block", "brass_casing", "brass_hand",
                                  "electron_tube", "precision_mechanism", "mechanical_arm", "mechanical_crafter", "deployer",
                                  "blaze_burner", "empty_blaze_burner", "blaze_cake", "blaze_cake_base", "steam_engine")],
    *[f"{m}={U}" for m in ("create_aeronautics*", "aeronautics*", "simulated*", "aero*", "immersive_aircraft", "create_new_age",
                           "createdieselgenerators", "petrochem", "powergrid", "electroenergetics", "createaddition",
                           "createpropulsion", "create_submarine", "create_abyss", "create_high_seas", "createornithopterglider",
                           "createrailwaysnavigator", "create_train_parts", "drivebywire*", "cgs",
                           "railways", "numismatics", "computercraft", "ccsconnector", "simpleradio", "createbigcannons", "cbc_at",
                           "cbcatfix", "cbc_cryo_cannon", "chromeware", "spore", "sporeinquisition", "sophisticatedairtank",
                           "coastersengineered", "tracks", "offroad", "offroadstepup", "create_lnl", "hotstuff", "compactflap",
                           "dashpanels", "drivebysable", "vsfluidlink", "sable_schematic_api", "synaxis", "let_it_walk",
                           "sinfyukesmod", "cmpackagepipebomb", "cmparallelpipes", "hostile_skies", "sable_player_ragdoll",
                           "linearbearing", "kineticgrip", "buildinggadgets2", "create_mob_spawners", "create_sa", "create_radar",
                           "create_flight_control", "createthrusters", "create_hypertube", "create_mobile_packages",
                           "create_tweaked_controllers", "createtransmission", "create_pattern_schematics", "createshufflefilter",
                           "sim_copycats")],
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
