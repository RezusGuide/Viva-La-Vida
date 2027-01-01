# Часть Б (решения Батыра 22.12): вид знания и цепочки «сначала то».
# Вид: skill (умение, по умолчанию) — запирает предметы и идёт в испытание; encounter (встреча) — увидел существо или место,
# ничего не запирает (добыча открыта со стадией), в испытание не идёт; feat (подвиг) — файлы подвигов, отдельно.
# Цепочки: знание не приходит, пока не изучено всё из списка; приходят по одному, с задержкой knowledge.chainDelaySeconds.
# Ссылаться только на знание той же или прошлой стадии; круги и глубину больше 4 проверяет gen.py, тупики — reach.py.

ENCOUNTERS = {
    # стадия 1
    "chicken", "cow", "creeper", "enderman", "pig", "sheep", "skeleton", "slime", "spider", "zombie",
    # стадия 2
    "am_animals", "am_caves", "am_nether", "am_predators", "am_sea", "am_sky", "bf_ashlord", "bf_helvar", "bf_kraken", "bf_pirates",
    "bf_sandworm", "bf_yeti", "blaze", "deep_dark", "ghast", "ln_cultists", "ln_executioners", "ln_furnace", "ln_ghosts", "ln_mushlins",
    "magma_cube", "piglins", "strider", "wither_skeleton",
    # стадия 3
    "ac_abyssal", "ac_candy", "ac_forlorn", "ac_hullbreaker", "ac_luxtructosaurus", "ac_magnetic", "ac_primordial", "aether_creatures",
    "aether_dungeons", "am_end", "am_void_worm", "deep_aether", "deep_aether_storm", "ender_dragon", "ia_gunslingers", "iaf_creatures",
    "iaf_dragons", "iaf_dread", "wither",
    # стадия 4
    "ac_toxic", "ac_tremorzilla", "conductor", "evolved", "hiveminds", "infection", "orion_machines",
    # стадия 5
    "northstar_planets",
}
# Изучаются взглядом, но учат делу — умения: beekeeping, horses, armadillo, turtle, sniffer, trials, conduit, shulker.

_CHAINS = {
    # стадия 1: верстак — начало всего
    "crafting_table": ("wooden_tools", "chest", "boats", "bed", "composter", "village_crafts", "archery", "furnace", "bread", "fishing",
                       "lead", "leather_armor", "campfire", "writing"),
    "wooden_tools": ("stone_tools",),
    "furnace": ("glass", "copper_craft", "smoker"),
    "copper_craft": ("optics",),
    # стадия 2
    "stone_tools": ("iron_tools",),
    "iron_tools": ("iron_armor", "bucket", "anvil", "rails", "crossbow", "blast_furnace", "flint_and_steel", "redstone_basics",
                   "diamond_tools", "cutting_board", "builder_tools", "skillet", "cooking_pot"),
    "redstone_basics": ("mechanisms", "navigation"),
    "mechanisms": ("tiny_redstone",),
    "diamond_tools": ("enchanting",),
    "nether_portal": ("nether_wart", "respawn_anchor"),
    "nether_wart": ("brewing",),
    "backpack": ("backpack_upgrades",),
    "storage_basic": ("storage_upgrades",),
    "storage_upgrades": ("storage_network",),
    "golden_gear": ("golden_food",),
    # стадия 3: Create по порядку
    "andesite_alloy": ("shafts_and_cogs",),
    "shafts_and_cogs": ("water_wheel", "windmill", "gearbox", "engineering_tools", "press_and_basin", "millstone", "mechanical_drill",
                        "mechanical_saw", "belts", "encased_fan", "bearings_and_pistons", "farm_machines", "pipes_and_pumps",
                        "create_redstone"),
    "press_and_basin": ("mixer",),
    "pipes_and_pumps": ("fluid_tanks",),
    "belts": ("packaging", "item_vault"),
    "bearings_and_pistons": ("minecart_contraptions", "pulleys_and_gantries"),
    "end_portal": ("ender_chest",),
    # стадия 4
    "brass": ("precision_parts", "brass_logistics", "sequenced_kinetics"),
    "precision_parts": ("mechanical_crafter", "deployer", "mechanical_arm", "brass_gadgets"),
    "cyber_surgery": ("cyber_optics", "cyber_limbs", "cyber_organs", "cyberdecks"),
    "cyber_organs": ("sandevistan",),
    "levitite": ("physics_assembly",),
    "physics_assembly": ("propellers", "envelopes", "ship_controls"),
    "ship_controls": ("ship_mechanics", "ship_sensors", "ship_computers", "air_freight", "flight_control"),
    "jet_engines": ("missiles",),
    "trains": ("couplers",),
    "cannon_basics": ("cannon_foundry", "autocannons"),
    "cannon_foundry": ("cannon_shells",),
    "cannon_shells": ("cbc_advanced",),
    # стадия 5
    "uranium": ("enrichment", "planet_breaker"),
    "enrichment": ("reactor",),
    "northstar_telescope": ("northstar_circuits",),
    "northstar_circuits": ("northstar_rocketry", "planet_breaker"),
    "northstar_life_support": ("northstar_air",),
}

REQUIRES = {}
for _parent, _children in _CHAINS.items():
    for _c in _children:
        REQUIRES.setdefault(_c, []).append(_parent)
