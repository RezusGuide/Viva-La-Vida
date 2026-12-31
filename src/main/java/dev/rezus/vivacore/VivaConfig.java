package dev.rezus.vivacore;

import java.util.List;
import java.util.function.Supplier;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Серверный конфиг Viva Core. Все числа будущих функций добавляются сюда, а не в код.
 * Каждый раздел соответствует модулю (пакету) мода.
 */
public final class VivaConfig {
    /** Состав стороны лаборатории по поясам: до 3 000 — тяжёлые, до 12 500 — пехота и снайперы, до 29 500 — дроны. */
    static final List<String> LAB_COMPOSITION_DEFAULT = List.of("3000=infantry_heavy|mech_walker|sniper|tank",
            "12500=infantry_heavy|infantry_light|sniper", "29500=scout_drone|infantry_light|swarm_unit");
    /** Задача 22: Jackpot — корень из золотой руды (код мода), фишки и контракты у Дилера; дикий виноград Vinery — с кустов. */
    /** Задача 22, п. 5: дроп из кода мобов Ice and Fire и находки Эфира — без таблиц добычи, аудит их иначе не видит. */
    static final List<String> MODS_22_5_NATURAL = List.of("iceandfire:dragonscales_red", "iceandfire:dragonscales_green", "iceandfire:dragonscales_bronze", "iceandfire:dragonscales_gray", "iceandfire:dragonscales_blue", "iceandfire:dragonscales_white", "iceandfire:dragonscales_sapphire", "iceandfire:dragonscales_silver", "iceandfire:dragonscales_electric", "iceandfire:dragonscales_amethyst", "iceandfire:dragonscales_copper", "iceandfire:dragonscales_black", "iceandfire:fire_dragon_blood", "iceandfire:ice_dragon_blood", "iceandfire:lightning_dragon_blood", "iceandfire:sea_serpent_scales_blue", "iceandfire:sea_serpent_scales_bronze", "iceandfire:sea_serpent_scales_deepblue", "iceandfire:sea_serpent_scales_green", "iceandfire:sea_serpent_scales_purple", "iceandfire:sea_serpent_scales_red", "iceandfire:sea_serpent_scales_teal", "aether:black_moa_egg", "deep_aether:stratus_smithing_template", "deep_aether:stormforged_smithing_template");
    static final List<String> JACKPOT_VINERY_NATURAL = List.of("jackpot:root_of_all_evil", "jackpot:chip", "jackpot:life_chip", "jackpot:contract", "jackpot:lucky_ticket", "jackpot:mulligan_ticket", "vinery:red_grape", "vinery:savanna_grapes_red", "vinery:savanna_grapes_white", "vinery:taiga_grapes_red", "vinery:taiga_grapes_white", "vinery:jungle_grapes_red", "vinery:jungle_grapes_white");
    /** Задача 22, п. 5: драконы и Эфир — стадия 3, космос Northstar — стадия 5; земля после драконьего огня — стадия 1. */
    static final List<String> MODS_22_5_STAGES = java.util.stream.Stream.concat(java.util.stream.Stream.of(
            "iceandfire=samosoznanie", "dragonworks=samosoznanie", "aether=samosoznanie", "deep_aether=samosoznanie",
            "aether_villages=samosoznanie", "northstar=ozarenie", "cnbridge=ozarenie"),
            java.util.stream.Stream.of("chared_dirt", "chared_grass", "chared_stone", "chared_cobblestone", "chared_gravel", "chared_dirt_path",
                    "ash", "frozen_dirt", "frozen_grass", "frozen_stone", "frozen_cobblestone", "frozen_gravel", "frozen_dirt_path",
                    "frozen_splinters", "dragon_ice", "dragon_ice_spikes", "crackled_dirt", "crackled_grass", "crackled_stone",
                    "crackled_cobblestone", "crackled_gravel", "crackled_dirt_path", "burnt_torch").map(i -> "iceandfire:" + i + "=rozhdenie"))
            .toList();
    /** Задача 22, п. 5: кто из Ice and Fire ломает блоки сам, без событий. */
    static final List<String> IAF_GRIEFERS = List.of("iceandfire:fire_dragon", "iceandfire:ice_dragon", "iceandfire:lightning_dragon",
            "iceandfire:fire_dragon_charge", "iceandfire:ice_dragon_charge", "iceandfire:lightning_dragon_charge", "iceandfire:cyclops",
            "iceandfire:troll", "iceandfire:sea_serpent", "iceandfire:deathworm", "iceandfire:hydra_breath");
    static final List<String> IAF_CHARGES = List.of("iceandfire:fire_dragon_charge", "iceandfire:ice_dragon_charge", "iceandfire:lightning_dragon_charge");
    /** Задача 22, п. 5: руды Ice and Fire под маской до стадии 3. */
    static final List<String> MODS_22_5_ORE_MASKS = List.of("iceandfire:silver_ore=minecraft:stone=samosoznanie",
            "iceandfire:deepslate_silver_ore=minecraft:deepslate=samosoznanie", "iceandfire:sapphire_ore=minecraft:stone=samosoznanie");
    /** Задача 22, п. 5: Эфир — со стадии 3, планеты и орбиты Northstar — со стадии 5. */
    static final List<String> MODS_22_5_DIMENSIONS = java.util.stream.Stream.concat(java.util.stream.Stream.of("aether:the_aether=samosoznanie"),
            java.util.stream.Stream.of("earth_orbit", "moon", "mars", "mars_orbit", "venus", "venus_orbit", "mercury", "mercury_orbit")
                    .map(d -> "northstar:" + d + "=ozarenie")).toList();

    /** Задача 22: боссы Bosses'Rise (block_factorys_bosses) в ивент «Атака босса»; стадии — events.boss_stages. */
    static final List<String> BOSSES_RISE = List.of("yeti=block_factorys_bosses:yeti|1", "sandworm=block_factorys_bosses:sandworm|2",
            "underworld_knight=block_factorys_bosses:underworld_knight|1", "infernal_dragon=block_factorys_bosses:infernal_dragon|1");
    /** Прежний состав (зоны под постройки в 10 000) — для миграции. */
    static final List<String> LAB_COMPOSITION_OLD = List.of("1000=infantry_heavy|mech_walker|sniper|tank",
            "4000=infantry_heavy|infantry_light|sniper", "9500=scout_drone|infantry_light|swarm_unit");

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // --- home: испытание «Приятный дом» (заметка «03 Этап 1 — Земля») ---
    public static final ModConfigSpec.IntValue HOME_MAX_MEMBERS;
    public static final ModConfigSpec.IntValue HOME_COMMAND_PERMISSION;

    static {
        BUILDER.comment("Испытание «Приятный дом» (Этап 1, стадия 2)").push("home");
        HOME_MAX_MEMBERS = BUILDER
                .comment("Сколько игроков может жить в одном доме")
                .defineInRange("maxMembers", 2, 1, 16);
        HOME_COMMAND_PERMISSION = BUILDER
                .comment("Уровень прав для /viva admin home (2 = оператор)")
                .defineInRange("commandPermissionLevel", 2, 0, 4);
        BUILDER.pop();
    }

    // --- builder: кот-строитель (заметка 29, Р2) ---
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> BUILDER_NICKS;
    public static final ModConfigSpec.BooleanValue BUILDER_HOME_TRIAL;
    private static final ModConfigSpec.IntValue builderActiveDays, builderNoteLength, builderRequestRadius, builderScanCells;
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends Integer>> builderQualityMarks;

    static {
        BUILDER.comment("Кот-строитель: принимает дома и стройки").push("builder");
        BUILDER_NICKS = BUILDER
                .comment("Ники строителя (латиница, как при входе на сервер). Эти игроки — не участники: их знания не открывают стадии,",
                        "армия и события на них не идут, кота, записки и дороги к деревне у них нет. Права оператора роль не даёт")
                .defineListAllowEmpty("nicks", java.util.List.of("Bimbus_Senior"), () -> "", o -> o instanceof String);
        BUILDER_HOME_TRIAL = BUILDER
                .comment("Стадия 3 открывается сама, когда у всех активных игроков дом с печатью и набрана доля умений стадии 2.",
                        "false — только командой /viva admin stage set")
                .define("homeTrial", true);
        builderActiveDays = BUILDER
                .comment("Активный игрок — был в игре за столько дней. Остальных «дома у всех» не ждёт. 3, а не 7: гость, зашедший раз, не держит стадию неделю")
                .defineInRange("activeDays", 3, 1, 365);
        builderNoteLength = BUILDER.comment("Сколько знаков в своей записке строителя").defineInRange("noteLength", 200, 20, 500);
        builderQualityMarks = BUILDER
                .comment("Сколько галочек нужно для «Жить можно», «Уютно» и «Уходить не хочется»; меньше первого — «Тесно»")
                .defineList("qualityMarks", java.util.List.of(3, 4, 6), () -> 1, o -> o instanceof Integer n && n >= 0 && n <= 6);
        builderRequestRadius = BUILDER.comment("Бланк берёт данные заявки, если она не дальше стольких блоков").defineInRange("requestRadius", 48, 8, 256);
        builderScanCells = BUILDER
                .comment("Осмотр дома для подсказки: не больше стольких клеток воздуха. Комната больше — считается улицей")
                .defineInRange("scanCells", 8000, 500, 50000);
        BUILDER.pop();
    }

    // --- wheels: лимит водяных колёс Create (заметка «13 Мир, спавнер, колёса», тест 17) ---
    public static final ModConfigSpec.BooleanValue WHEELS_ENABLED;
    public static final ModConfigSpec.IntValue WHEELS_MAX_PER_NETWORK;
    private static final ModConfigSpec.BooleanValue WHEELS_OFF_ONCE;
    public static final ModConfigSpec.IntValue WHEELS_CHECK_INTERVAL;

    static {
        BUILDER.comment("Лимит водяных колёс Create в одной кинетической сети").push("wheels");
        WHEELS_ENABLED = BUILDER
                .comment("Включить лимит. С 19.12.2026 по умолчанию выключен (попросили игроки)")
                .define("enabled", false);
        WHEELS_MAX_PER_NETWORK = BUILDER
                .comment("Сколько водяных колёс (малых и больших, каждое как одно) работает в одной сети")
                .defineInRange("maxPerNetwork", 3, 0, 1024);
        WHEELS_CHECK_INTERVAL = BUILDER
                .comment("Как часто (в тиках) каждое колесо перепроверяет лимит")
                .defineInRange("checkIntervalTicks", 10, 1, 1200);
        WHEELS_OFF_ONCE = BUILDER
                .comment("Служебное: старый конфиг уже перенесён (лимит выключен один раз). Не менять")
                .define("turnedOffOnce", false);
        BUILDER.pop();
    }

    // --- zhiva: Жива и твист с имплантом (заметка «02 Сюжет и Жива», тест 36) ---
    public static final ModConfigSpec.IntValue ZHIVA_PHRASE_COOLDOWN;
    public static final ModConfigSpec.IntValue ZHIVA_LOW_HEALTH_PERCENT;
    public static final ModConfigSpec.IntValue ZHIVA_HEALTH_CHECK_TICKS;
    public static final ModConfigSpec.DoubleValue ZHIVA_DEVICE_REACH;

    static {
        BUILDER.comment("Жива: голос и устройство имплантирования").push("zhiva");
        ZHIVA_PHRASE_COOLDOWN = BUILDER
                .comment("Одна и та же фраза Живы не чаще, чем раз в столько секунд")
                .defineInRange("phraseCooldownSeconds", 60, 0, 86400);
        ZHIVA_LOW_HEALTH_PERCENT = BUILDER
                .comment("Здоровье ниже стольких процентов → фраза про опасность")
                .defineInRange("lowHealthPercent", 30, 0, 100);
        ZHIVA_HEALTH_CHECK_TICKS = BUILDER
                .comment("Как часто (в тиках) проверять здоровье игрока")
                .defineInRange("healthCheckTicks", 20, 1, 1200);
        ZHIVA_DEVICE_REACH = BUILDER
                .comment("Запас дальности (в блоках) сверх обычной дальности руки для действий в устройстве")
                .defineInRange("deviceReachBuffer", 1.0, 0.0, 16.0);
        BUILDER.pop();
    }

    // --- army: армия ОРИОНа (заметка «16 Враги-армия», тесты 24 и 27) ---
    public static final ModConfigSpec.BooleanValue ARMY_ENABLED;
    public static final ModConfigSpec.IntValue ARMY_PATROL_RADIUS;
    public static final ModConfigSpec.IntValue ARMY_PATROL_HEIGHT;
    public static final ModConfigSpec.IntValue ARMY_SECTOR_SIZE;
    public static final ModConfigSpec.DoubleValue ARMY_SIGHT_RANGE;
    public static final ModConfigSpec.DoubleValue ARMY_ALARM_PER_SIGHT;
    public static final ModConfigSpec.DoubleValue ARMY_ALARM_PER_KILL;
    public static final ModConfigSpec.DoubleValue ARMY_ALARM_DECAY;
    public static final ModConfigSpec.IntValue ARMY_WAVE_THRESHOLD;
    public static final ModConfigSpec.IntValue ARMY_WAVE_DELAY;
    public static final ModConfigSpec.IntValue ARMY_WAVE_WARNING;
    public static final ModConfigSpec.DoubleValue ARMY_WAVE_DISTANCE;
    public static final ModConfigSpec.IntValue ARMY_MAX_MACHINES;
    public static final ModConfigSpec.IntValue ARMY_MAX_HEAVY;
    public static final ModConfigSpec.DoubleValue ARMY_HEAVY_GROUP_RADIUS;
    public static final ModConfigSpec.IntValue ARMY_HEAVY_DESPAWN;
    @SuppressWarnings("unchecked")
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>>[] ARMY_WAVES = new ModConfigSpec.ConfigValue[5];

    /** Числа одной машины: army.<id>.* (оружие — задача 7: урон, перезарядка, очередь, разброс, скорость снаряда). */
    public record Machine(ModConfigSpec.DoubleValue health, ModConfigSpec.DoubleValue speed,
                          ModConfigSpec.DoubleValue armor, ModConfigSpec.DoubleValue fireRange,
                          ModConfigSpec.DoubleValue detectRange,
                          ModConfigSpec.DoubleValue damage, ModConfigSpec.IntValue cooldown,
                          ModConfigSpec.IntValue burst, ModConfigSpec.IntValue burstGap,
                          ModConfigSpec.DoubleValue spread, ModConfigSpec.DoubleValue projectileSpeed) {}

    // особые параметры оружия
    public static final ModConfigSpec.DoubleValue HELI_ROCKET_DAMAGE;
    public static final ModConfigSpec.IntValue HELI_ROCKET_COOLDOWN;
    public static final ModConfigSpec.DoubleValue HELI_ROCKET_POWER;
    public static final ModConfigSpec.DoubleValue HELI_ROCKET_SPEED;
    public static final ModConfigSpec.DoubleValue TANK_SHELL_POWER;
    public static final ModConfigSpec.DoubleValue HEAVY_FRONT_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue HEAVY_SHIELD_ANGLE;
    public static final ModConfigSpec.IntValue SNIPER_LASER_TICKS;
    public static final ModConfigSpec.DoubleValue SWARM_AURA_RADIUS;
    // разрушение, цели, заражение
    public static final ModConfigSpec.IntValue ARMY_PIERCE_BLOCKS;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> ARMY_TARGETS_ORION;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> ARMY_TARGETS_INFECTED;
    public static final ModConfigSpec.DoubleValue ARMY_INFECTION_CHANCE;
    public static final ModConfigSpec.BooleanValue ARMY_HITSCAN_BULLETS;
    public static final ModConfigSpec.IntValue ARMY_DIRECT_DRIVE;
    public static final ModConfigSpec.IntValue ARMY_SHUTDOWN_SECONDS;
    public static final ModConfigSpec.DoubleValue ARMY_ALERT_RANGE;
    public static final ModConfigSpec.IntValue ARMY_GRUDGE_TICKS;
    public static final ModConfigSpec.DoubleValue HELI_CRUISE_HEIGHT;
    public static final ModConfigSpec.DoubleValue HELI_ORBIT_RADIUS;
    public static final ModConfigSpec.DoubleValue HELI_PATROL_RADIUS;
    public static final ModConfigSpec.DoubleValue HELI_ATTACK_RANGE;
    public static final ModConfigSpec.DoubleValue HELI_SEARCH_RANGE;
    public static final ModConfigSpec.DoubleValue HELI_CLIMB_SPEED;
    public static final ModConfigSpec.DoubleValue HELI_SPREAD_FACTOR;
    public static final ModConfigSpec.IntValue HELI_RUN_INTERVAL;
    public static final ModConfigSpec.DoubleValue HELI_RUN_HEIGHT_FACTOR;
    public static final ModConfigSpec.DoubleValue ARMY_HITSCAN_RANGE_FACTOR;
    public static final ModConfigSpec.DoubleValue ARMY_TRACER_SEND_RANGE;
    public static final ModConfigSpec.IntValue ARMY_MAX_PROJECTILES;
    public static final ModConfigSpec.IntValue ARMY_MAX_EXPLOSIONS;

    /** Размер машины (задача 11): масштаб модели и стволов, хитбокс. */
    public record MachineSize(ModConfigSpec.DoubleValue scale, ModConfigSpec.DoubleValue hitboxWidth, ModConfigSpec.DoubleValue hitboxHeight) {}

    private static final java.util.Map<dev.rezus.vivacore.army.MachineType, MachineSize> SIZES =
            new java.util.EnumMap<>(dev.rezus.vivacore.army.MachineType.class);
    private static final java.util.Map<dev.rezus.vivacore.army.MachineType, Machine> MACHINES =
            new java.util.EnumMap<>(dev.rezus.vivacore.army.MachineType.class);
    private static final ModConfigSpec.DoubleValue[] heliRocket = new ModConfigSpec.DoubleValue[3];
    private static final ModConfigSpec.DoubleValue[] heli = new ModConfigSpec.DoubleValue[8];
    private static final ModConfigSpec.IntValue[] heliRun = new ModConfigSpec.IntValue[1];
    private static final ModConfigSpec.IntValue[] heliRocketCd = new ModConfigSpec.IntValue[1];
    private static final ModConfigSpec.DoubleValue[] tankPower = new ModConfigSpec.DoubleValue[1];
    private static final ModConfigSpec.DoubleValue[] heavyShield = new ModConfigSpec.DoubleValue[2];
    private static final ModConfigSpec.IntValue[] sniperLaser = new ModConfigSpec.IntValue[1];
    private static final ModConfigSpec.DoubleValue[] swarmRadius = new ModConfigSpec.DoubleValue[1];
    /** Мех-титан (army.mech_titan.*): числа луча, ракет, топота и прочего — см. блок в конструкторе. */
    /** Тактика армии (army.tactics.*): отряд, отход, ЭМИ, пробой стен, адаптация к игроку. */
    private static final ModConfigSpec.DoubleValue[] tacD = new ModConfigSpec.DoubleValue[16];
    private static final ModConfigSpec.IntValue[] tacI = new ModConfigSpec.IntValue[10];
    private static final ModConfigSpec.BooleanValue[] tacB = new ModConfigSpec.BooleanValue[6];
    /** Наводка (army.tactics.farAggro, spotter, seismic, siege), команда /viva test army, вертолёт-босс (army.gunship_boss). */
    private static ModConfigSpec.BooleanValue farAggro, seismicDeploy, testSpotter;
    private static ModConfigSpec.DoubleValue farAggroRange, spotHover, spotSpeed, spotShare, spotLose, spotAcquire,
            seisRadius, seisShare, seisSpacing, siegeRetreat, testDistance,
            gunMissileDamage, gunMissilePower, gunMissileSpeed, gunMissileTurn, gunBombPower, gunRunHeight, gunRunLength,
            gunCruise, gunShipPadding, gunBossBar, gunMissileRange;
    private static ModConfigSpec.IntValue seisCooldown, siegeDrop, testMarkSeconds, gunMissileCooldown, gunMissileCount,
            gunMissileLifetime, gunRunCooldown, gunBombs, gunBombGap, gunBombFuse, gunShaftInterval, spotMarkTicks;
    private static ModConfigSpec.ConfigValue<java.util.List<? extends String>> breachMachines, testSquad;
    private static ModConfigSpec.BooleanValue infAntiAir, reachOn;
    private static ModConfigSpec.IntValue reachDelay, reachCooldown;
    private static ModConfigSpec.DoubleValue reachRange, reachSpeed, reachDamage;
    private static final ModConfigSpec.DoubleValue[] swarmChase = new ModConfigSpec.DoubleValue[1];
    /** Как враги замечают игрока по следу: перечисление в Perception. */
    private static ModConfigSpec.BooleanValue percOn;
    private static ModConfigSpec.DoubleValue percVehicle, percAir, percLoud, percShipSpeed;
    private static ModConfigSpec.IntValue percMark, percNotice;
    private static ModConfigSpec.DoubleValue infRange, infDamage, infSpeed, infTurn, infSporeAlert, infFollow;
    private static ModConfigSpec.IntValue infCooldown, infShooters;
    private static ModConfigSpec.DoubleValue titanPlayerShare;
    private static final ModConfigSpec.DoubleValue[] titanD = new ModConfigSpec.DoubleValue[20];
    private static final ModConfigSpec.IntValue[] titanI = new ModConfigSpec.IntValue[12];
    /** Страж ядра: удар, ракеты по летящим, фазы, поводок. */
    private static final ModConfigSpec.DoubleValue[] guardD = new ModConfigSpec.DoubleValue[10];
    private static final ModConfigSpec.IntValue[] guardI = new ModConfigSpec.IntValue[4];

    /** Значения оружия по умолчанию: урон, перезарядка, очередь, пауза, разброс, скорость. Баланс — в конфиге. */
    private static double weaponDefault(dev.rezus.vivacore.army.MachineType t, int i) {
        double[] v = switch (t.weapon()) {
            case RIFLE -> new double[] {3, 40, 3, 4, 3.0, 3.0};
            case CANNON -> new double[] {7, 50, 1, 1, 2.0, 2.5};
            case SNIPER -> new double[] {14, 100, 1, 1, 0.3, 5.0};
            case HELICOPTER -> new double[] {3, 30, 5, 2, 4.0, 3.5};
            case MECH -> new double[] {6, 40, 2, 5, 2.0, 3.0};
            case TANK -> new double[] {16, 100, 1, 1, 1.0, 2.2};
            case SWARM -> new double[] {2, 10, 1, 1, 0.0, 1.0};
            case TITAN -> new double[] {4, 30, 8, 2, 2.5, 3.0}; // пулемёт титана по летящим
            case GUNSHIP -> new double[] {4, 24, 8, 2, 3.0, 3.5}; // очередь вертолёта-босса по наземным и летящим
            case GUARDIAN -> new double[] {12, 70, 2, 8, 2.0, 1.8}; // залп снарядов стража ядра (в фазах — больше и чаще)
            case DRONE -> new double[] {2, 40, 3, 4, 3.0, 3.0}; // лёгкий пулемёт дрона-разведчика
            case NONE -> new double[] {0, 100, 1, 1, 0.0, 1.0};
        };
        return v[i];
    }

    static {
        BUILDER.comment("Армия ОРИОНа").push("army");
        ARMY_ENABLED = BUILDER
                .comment("Армия включена: тревога растёт и приходят волны (выключено до стадий; /viva admin army on|off)")
                .define("enabled", false);
        ARMY_PATROL_RADIUS = BUILDER
                .comment("Радиус патруля вокруг точки появления, блоки")
                .defineInRange("patrolRadius", 8, 1, 64);
        ARMY_PATROL_HEIGHT = BUILDER
                .comment("Летающие машины держатся на столько блоков над землёй (± половина)")
                .defineInRange("patrolHeight", 4, 0, 32);

        BUILDER.comment("Тревога участков").push("alarm");
        ARMY_SECTOR_SIZE = BUILDER
                .comment("Размер участка тревоги, блоки (квадрат)")
                .defineInRange("sectorSize", 256, 16, 4096);
        ARMY_SIGHT_RANGE = BUILDER
                .comment("Дальность, на которой дрон-разведчик видит игрока (прямая видимость), блоки")
                .defineInRange("droneSightRange", 24.0, 1.0, 128.0);
        ARMY_ALARM_PER_SIGHT = BUILDER
                .comment("Сколько тревоги добавляет дрон за каждую секунду, пока видит игрока")
                .defineInRange("perDroneSightSecond", 0.05, 0.0, 4.0);
        ARMY_ALARM_PER_KILL = BUILDER
                .comment("Сколько тревоги добавляет убийство машины ОРИОНа игроком")
                .defineInRange("perKill", 0.5, 0.0, 4.0);
        ARMY_ALARM_DECAY = BUILDER
                .comment("На сколько тревога падает за минуту, пока в участке нет игроков")
                .defineInRange("decayPerMinute", 0.5, 0.0, 4.0);
        BUILDER.pop();

        BUILDER.comment("Волны подкрепления").push("waves");
        ARMY_WAVE_THRESHOLD = BUILDER
                .comment("С какого уровня тревоги (1–4) приходят волны")
                .defineInRange("threshold", 1, 1, 4);
        ARMY_WAVE_DELAY = BUILDER
                .comment("Сколько секунд игрок должен пробыть в участке, чтобы пришла волна")
                .defineInRange("delaySeconds", 60, 5, 3600);
        ARMY_WAVE_WARNING = BUILDER
                .comment("За сколько секунд до волны — звук и сообщение")
                .defineInRange("warningSeconds", 10, 0, 600);
        ARMY_WAVE_DISTANCE = BUILDER
                .comment("На каком расстоянии от игрока появляется волна (край видимости), блоки")
                .defineInRange("spawnDistance", 28.0, 8.0, 96.0);
        String[][] waves = {null,
                {"scout_drone*2"},
                {"swarm_unit", "infantry_light*2", "spotter_drone"},
                {"helicopter|mech_walker", "infantry_light", "spotter_drone"},
                {"tank", "mech_walker"}};
        for (int level = 1; level <= 4; level++) {
            ARMY_WAVES[level] = BUILDER
                    .comment("Состав волны при тревоге " + level + ": id машины, «*N» — сколько, «a|b» — одна из")
                    .defineListAllowEmpty("level" + level, java.util.List.of(waves[level]), () -> "scout_drone", o -> o instanceof String);
        }
        BUILDER.pop();

        BUILDER.comment("Лимиты").push("limits");
        ARMY_MAX_MACHINES = BUILDER
                .comment("Всего машин ОРИОНа на сервере, не больше")
                .defineInRange("maxMachines", 40, 0, 1000);
        ARMY_MAX_HEAVY = BUILDER
                .comment("Тяжёлых машин (мех, танк, вертолёт) на группу игроков, не больше")
                .defineInRange("maxHeavyPerGroup", 2, 0, 50);
        ARMY_HEAVY_GROUP_RADIUS = BUILDER
                .comment("Радиус «группы игроков» для лимита тяжёлых, блоки")
                .defineInRange("heavyGroupRadius", 128.0, 16.0, 1024.0);
        ARMY_HEAVY_DESPAWN = BUILDER
                .comment("Тяжёлые без игроков в радиусе 64 блоков исчезают через столько секунд")
                .defineInRange("heavyDespawnSeconds", 120, 10, 3600);
        BUILDER.pop();

        BUILDER.comment("Правило vivaArmyGriefing (игровое правило, по умолчанию true): при выключенном вместо взрывных — сквозные снаряды")
                .push("griefing");
        ARMY_PIERCE_BLOCKS = BUILDER
                .comment("Сколько лёгких блоков (тег vivacore:pierceable) пробивает сквозной снаряд")
                .defineInRange("pierceBlocks", 2, 0, 16);
        BUILDER.pop();

        BUILDER.comment("Кто с кем воюет: «@player» — игроки (не творческий, не наблюдатель), «@orion» — машины ОРИОНа,",
                "«@infected» — заражённые машины, «#тег» — тег сущностей, «мод:*» — все сущности мода, «мод:id» — одна сущность").push("targets");
        ARMY_TARGETS_ORION = BUILDER
                .comment("Цели машин ОРИОНа")
                .defineListAllowEmpty("orion", java.util.List.of("@player", "#minecraft:raiders", "spore:*", "@infected"),
                        () -> "@player", o -> o instanceof String);
        ARMY_TARGETS_INFECTED = BUILDER
                .comment("Цели заражённых машин (мобов Spore не трогают)")
                .defineListAllowEmpty("infected", java.util.List.of("@player", "@orion", "#minecraft:raiders"),
                        () -> "@player", o -> o instanceof String);
        BUILDER.pop();

        BUILDER.comment("Заражение захватывает армию (тест 26)").push("infection");
        ARMY_INFECTION_CHANCE = BUILDER
                .comment("Шанс, что машина ОРИОНа, убитая мобом Spore или заражённой машиной, встанет заражённой")
                .defineInRange("convertChance", 0.5, 0.0, 1.0);
        BUILDER.pop();

        BUILDER.comment("Экономия в бою (тест 38, задача 9): пули — мгновенный выстрел без сущности, лимиты снарядов и взрывов")
                .push("combat");
        ARMY_DIRECT_DRIVE = BUILDER
                .comment("Задача 11: танк и мех без найденного пути едут к цели напрямую столько тиков (потом снова ищут путь)")
                .defineInRange("directDriveTicks", 60, 0, 1200);
        ARMY_SHUTDOWN_SECONDS = BUILDER
                .comment("Задача 11: после отмены программы ОРИОНа машины ОРИОНа отключаются (анимация death, без дропа)",
                        "в течение стольких секунд — каждая в случайный момент")
                .defineInRange("shutdownSeconds", 20, 0, 600);
        ARMY_HITSCAN_BULLETS = BUILDER
                .comment("Пули — мгновенный выстрел (true) или, как в задаче 7, снаряды-сущности (false; для сравнения нагрузки)")
                .define("hitscanBullets", true);
        ARMY_ALERT_RANGE = BUILDER
                .comment("Машина, заметив врага, показывает его своим в таком радиусе, блоки (0 — каждый воюет сам)")
                .defineInRange("alertRange", 32.0, 0.0, 128.0);
        ARMY_GRUDGE_TICKS = BUILDER
                .comment("Сколько тиков машина и её союзники атакуют того, кто её ударил, даже если его нет в списках целей")
                .defineInRange("grudgeTicks", 400, 0, 12000);
        ARMY_HITSCAN_RANGE_FACTOR = BUILDER
                .comment("Дальность мгновенного выстрела = дальность огня машины (army.<id>.fireRange) × это")
                .defineInRange("hitscanRangeFactor", 1.5, 1.0, 4.0);
        ARMY_TRACER_SEND_RANGE = BUILDER
                .comment("Пакет трассера (рисунок выстрела) шлётся игрокам не дальше этого от начала или конца выстрела, блоки")
                .defineInRange("tracerSendRange", 128.0, 16.0, 512.0);
        ARMY_MAX_PROJECTILES = BUILDER
                .comment("Не больше стольких снарядов-сущностей ОРИОНа (ракеты, снаряды танка, сквозные) одновременно в участке",
                        "army.alarm.sectorSize; сверх лимита машина пропускает выстрел")
                .defineInRange("maxProjectilesPerSector", 16, 0, 1000);
        ARMY_MAX_EXPLOSIONS = BUILDER
                .comment("Не больше стольких взрывов ОРИОНа за тик на сервере; лишние — без взрыва, только урон рядом")
                .defineInRange("maxExplosionsPerTick", 4, 0, 100);
        BUILDER.pop();

        // номера в «09 Тесты» нет — проверка: TacticsGameTests
        BUILDER.comment("Тактика: машины воюют отрядом и подстраиваются под игрока").push("tactics");
        BUILDER.comment("Фланги: пехота и снайперы с общей целью расходятся вокруг неё, а не идут толпой").push("flank");
        tacB[0] = BUILDER.define("enabled", true);
        tacD[0] = BUILDER.comment("На какой доле дальности огня машина держится от цели").defineInRange("standoff", 0.8, 0.2, 1.0);
        tacD[1] = BUILDER.comment("Угол между соседями по флангу, градусы").defineInRange("spacingDegrees", 50.0, 10.0, 180.0);
        BUILDER.pop();
        BUILDER.comment("Подавление: цель скрылась — машины ещё столько тиков бьют очередями туда, где видели её в последний раз").push("suppression");
        tacB[1] = BUILDER.define("enabled", true);
        tacI[0] = BUILDER.defineInRange("ticks", 60, 0, 600);
        BUILDER.pop();
        BUILDER.comment("Отход: подбитая машина отходит, отстреливаясь, вызывает подкрепление и чинится").push("retreat");
        tacB[2] = BUILDER.define("enabled", true);
        tacD[2] = BUILDER.comment("Отходит при здоровье ниже этой доли").defineInRange("health", 0.35, 0.0, 1.0);
        tacD[3] = BUILDER.comment("Возвращается в бой, починившись до этой доли").defineInRange("repairUntil", 0.8, 0.1, 1.0);
        tacD[4] = BUILDER.comment("Чинит за секунду такую долю здоровья").defineInRange("repairPerSecond", 0.03, 0.0, 1.0);
        tacI[1] = BUILDER.comment("Чинится, если её не били столько тиков").defineInRange("repairDelayTicks", 100, 0, 2400);
        tacD[5] = BUILDER.comment("Отходит на такое расстояние от цели, блоки").defineInRange("distance", 24.0, 4.0, 96.0);
        tacD[6] = BUILDER.comment("Вызов подкрепления: столько тревоги участку цели (0 — не вызывает)").defineInRange("callAlarm", 0.5, 0.0, 4.0);
        BUILDER.pop();
        BUILDER.comment("ЭМИ: дрон-разведчик глушит полёт — сбивает с элитр и тормозит летящий транспорт").push("emp");
        tacB[3] = BUILDER.define("enabled", true);
        tacD[7] = BUILDER.comment("Дальность, блоки").defineInRange("range", 24.0, 4.0, 128.0);
        tacI[2] = BUILDER.comment("Перезарядка дрона, тики").defineInRange("cooldownTicks", 300, 20, 12000);
        tacI[3] = BUILDER.comment("Сколько тиков после импульса нельзя снова раскрыть элитры, транспорт теряет ход").defineInRange("jamTicks", 80, 1, 1200);
        tacB[4] = BUILDER.comment("Сбитому игроку — медленное падение (чтобы ЭМИ не убивал падением)").define("slowFalling", true);
        BUILDER.pop();
        BUILDER.comment("Пробой: штурмовик и мех, не видя цель за стеной, закладывают заряд (только при vivaArmyGriefing;",
                "взрыв проходит через ExplosionEvent — приваты его чистят)").push("breach");
        tacI[4] = BUILDER.comment("Цель за стеной столько тиков — закладывает заряд").defineInRange("delayTicks", 100, 20, 2400);
        tacI[5] = BUILDER.comment("Запал, тики (машина успевает отойти)").defineInRange("fuseTicks", 60, 1, 200);
        tacI[6] = BUILDER.comment("Перезарядка, тики").defineInRange("cooldownTicks", 300, 20, 12000);
        tacD[9] = BUILDER.comment("Цель не дальше этого, блоки").defineInRange("range", 12.0, 2.0, 64.0);
        tacD[10] = BUILDER.comment("Сила взрыва (TNT = 4)").defineInRange("power", 2.5, 0.5, 8.0);
        breachMachines = BUILDER.comment("Кто закладывает заряды (id машин)").defineListAllowEmpty("machines",
                java.util.List.of("infantry_heavy", "mech_walker", "infantry_light", "infantry_heavy_infected", "mech_walker_infected"), () -> "infantry_heavy", o -> o instanceof String);
        siegeRetreat = BUILDER.comment("Заложив заряд, машина отходит на столько блоков и ждёт взрыва").defineInRange("retreatDistance", 8.0, 2.0, 32.0);
        siegeDrop = BUILDER.comment("Осада подземного игрока: машины спрыгивают в пробитую шахту с такой высоты без урона, блоки")
                .defineInRange("dropHeight", 16, 3, 64);
        BUILDER.pop();
        BUILDER.comment("Удар издалека: машина сразу знает, кто и откуда стрелял, и сообщает своим (ванильные мобы на удар вне",
                "обзора не реагируют — машины ОРИОНа опаснее)").push("farAggro");
        farAggro = BUILDER.define("enabled", true);
        farAggroRange = BUILDER.comment("Своим в этом радиусе от подбитой машины, блоки").defineInRange("range", 96.0, 0.0, 256.0);
        BUILDER.pop();
        BUILDER.comment("Дрон-наводчик «Хатиса»: висит над игроком выше досягаемости меча (с прыжка и с двух блоков:",
                "2 + 1,25 + 1,62 + 3 ≈ 7,9 блока), пока он жив — армия знает, где игрок").push("spotter");
        spotHover = BUILDER.comment("Высота над ногами игрока, блоки (под крышей и под землёй — над поверхностью над ним)").defineInRange("hoverHeight", 9.0, 3.0, 64.0);
        spotSpeed = BUILDER.comment("Скорость, блоки за тик").defineInRange("speed", 0.8, 0.1, 4.0);
        spotShare = BUILDER.comment("Сообщает машинам в этом радиусе от игрока, блоки").defineInRange("shareRange", 96.0, 8.0, 256.0);
        spotAcquire = BUILDER.comment("Берёт под наблюдение игрока в этом радиусе (прямая видимость), блоки").defineInRange("acquireRange", 48.0, 4.0, 256.0);
        spotLose = BUILDER.comment("Теряет игрока дальше этого, блоки").defineInRange("loseRange", 128.0, 8.0, 512.0);
        spotMarkTicks = BUILDER.comment("Метка держится столько тиков после последнего сообщения").defineInRange("markTicks", 100, 20, 2400);
        BUILDER.pop();
        BUILDER.comment("Сейсмодатчик ОРИОНа: пока стоит, машины знают, где игроки под землёй в его радиусе. Машина ставит его сама,",
                "если её цель ушла под землю").push("seismic");
        seisRadius = BUILDER.comment("Слышит игроков под землёй в этом радиусе, блоки").defineInRange("radius", 64.0, 8.0, 256.0);
        seisShare = BUILDER.comment("Сообщает машинам в этом радиусе от игрока, блоки").defineInRange("shareRange", 96.0, 8.0, 256.0);
        seismicDeploy = BUILDER.comment("Машины ставят датчик сами").define("deploy", true);
        seisCooldown = BUILDER.comment("Машина ставит датчик не чаще, тики").defineInRange("deployCooldownTicks", 1200, 20, 72000);
        seisSpacing = BUILDER.comment("Не ставит, если другой датчик ближе этого, блоки").defineInRange("spacing", 48.0, 4.0, 256.0);
        BUILDER.pop();
        BUILDER.comment("Адаптация: ОРИОН запоминает, чем игрок бьёт машины, и меняет манеру боя против него").push("doctrine");
        tacB[5] = BUILDER.define("enabled", true);
        tacI[7] = BUILDER.comment("Стиль определяется после стольких попаданий").defineInRange("minHits", 8, 1, 1000);
        tacD[11] = BUILDER.comment("Стиль — если его доля попаданий не меньше этой").defineInRange("share", 0.6, 0.34, 1.0);
        tacI[8] = BUILDER.comment("Память забывает половину за столько секунд").defineInRange("halfLifeSeconds", 300, 10, 86400);
        tacD[12] = BUILDER.comment("Ближний бой — дальше этого от машины; против бойца ближнего боя машины держат дистанцию, блоки").defineInRange("meleeDistance", 4.5, 1.0, 16.0);
        tacD[13] = BUILDER.comment("Против бойца ближнего боя машина отходит, если он ближе этого, блоки").defineInRange("kiteDistance", 7.0, 2.0, 32.0);
        tacI[9] = BUILDER.comment("Против стрелка машина меняет сторону шага уклонения раз в столько тиков").defineInRange("strafeTicks", 30, 5, 400);
        tacD[14] = BUILDER.comment("Против подрывника фланги шире во столько раз").defineInRange("spreadFactor", 1.6, 1.0, 4.0);
        tacD[15] = BUILDER.comment("Шаг уклонения против стрелка, блоки").defineInRange("strafeStep", 4.0, 1.0, 16.0);
        BUILDER.pop();
        BUILDER.pop();

        BUILDER.comment("Как враги (ОРИОН и заражение одинаково) замечают игрока сверх обычного зрения — по следу, раз в секунду").push("perception");
        percOn = BUILDER.define("enabled", true);
        percVehicle = BUILDER.comment("В летящем или едущем корабле (самолёт, вертолёт, дирижабль, мотоцикл Aeronautics) или на летящем транспорте:",
                "гул двигателя слышно на столько блоков, без прямой видимости").defineInRange("vehicleHearRange", 96.0, 0.0, 512.0);
        percAir = BUILDER.comment("На элитрах, реактивном ранце, в полёте: силуэт в небе видно на столько блоков (нужна прямая видимость)")
                .defineInRange("airSightRange", 64.0, 0.0, 512.0);
        percLoud = BUILDER.comment("Бежит или только что дрался: слышно на столько блоков сквозь стены").defineInRange("loudRange", 20.0, 0.0, 128.0);
        percShipSpeed = BUILDER.comment("Корабль на земле «гудит», если едет быстрее, блоков в секунду").defineInRange("shipSpeed", 2.0, 0.0, 100.0);
        percMark = BUILDER.comment("Заметившие знают, где игрок, столько тиков").defineInRange("markTicks", 100, 20, 12000);
        percNotice = BUILDER.comment("Сообщение «вас слышно/видно» — не чаще, секунды").defineInRange("noticeSeconds", 60, 0, 3600);
        BUILDER.pop();

        BUILDER.comment("Заражение воюет так же: машины и мобы Spore слышат удар издалека и сбивают летящих споровыми снарядами",
                "(сбивают с элитр; транспорт не глушат — пилоту урон)").push("infection_tactics");
        infAntiAir = BUILDER.comment("Споровые снаряды по летящим").define("antiAir", true);
        infRange = BUILDER.comment("Стреляют по летящему игроку не дальше, блоки").defineInRange("antiAirRange", 32.0, 4.0, 128.0);
        infCooldown = BUILDER.comment("Каждый стрелок — не чаще, тики").defineInRange("antiAirCooldownTicks", 100, 10, 2400);
        infShooters = BUILDER.comment("Стрелков на одного летящего игрока за секунду").defineInRange("antiAirShooters", 3, 1, 32);
        infDamage = BUILDER.comment("Урон спорового снаряда").defineInRange("sporeDamage", 3.0, 0.0, 100.0);
        infSpeed = BUILDER.comment("Скорость снаряда, блоки за тик").defineInRange("sporeSpeed", 0.9, 0.1, 5.0);
        infTurn = BUILDER.comment("Поворот к цели за тик, градусы").defineInRange("sporeTurnDegrees", 10.0, 0.0, 180.0);
        infSporeAlert = BUILDER.comment("Моб Spore, которого ударили издалека, поднимает мобов Spore в этом радиусе, блоки (0 — нет)").defineInRange("sporeAlertRange", 64.0, 0.0, 256.0);
        infFollow = BUILDER.comment("Поднятым мобам Spore дальность преследования увеличивается на столько блоков").defineInRange("sporeFollowBonus", 64.0, 0.0, 256.0);
        BUILDER.pop();

        BUILDER.comment("Враг не может достать игрока (крыша, угол, полёт): моб Spore и заражённая машина кидают споры (урон — army.infection_tactics.sporeDamage), босс события — обломок").push("reach");
        reachOn = BUILDER.define("enabled", true);
        reachDelay = BUILDER.comment("Столько секунд цель не ранена — бросок").defineInRange("delaySeconds", 8, 1, 120);
        reachCooldown = BUILDER.comment("Промахнулся — следующий бросок через столько секунд").defineInRange("cooldownSeconds", 5, 1, 120);
        reachRange = BUILDER.comment("Дальность броска, блоки").defineInRange("range", 48.0, 4.0, 128.0);
        reachSpeed = BUILDER.comment("Скорость, блоки за тик").defineInRange("speed", 1.1, 0.1, 5.0);
        reachDamage = BUILDER.comment("Урон обломка босса").defineInRange("bossDamage", 6.0, 0.0, 100.0);
        BUILDER.pop();

        BUILDER.comment("Команда /viva test army <игрок> <сколько> [машина]: отряд на поверхности идёт к игроку").push("test");
        testDistance = BUILDER.comment("Отряд появляется на таком расстоянии от игрока, блоки").defineInRange("distance", 40.0, 8.0, 128.0);
        testSquad = BUILDER.comment("Состав по кругу, если машина не указана").defineListAllowEmpty("squad",
                java.util.List.of("infantry_light", "infantry_heavy", "infantry_light", "sniper", "mech_walker"), () -> "infantry_light", o -> o instanceof String);
        testSpotter = BUILDER.comment("С отрядом прилетает дрон-наводчик").define("withSpotter", true);
        testMarkSeconds = BUILDER.comment("Отряд знает, где игрок, столько секунд").defineInRange("markSeconds", 600, 10, 7200);
        BUILDER.pop();

        BUILDER.comment("Вертолёт-босс «Табит» (army.gunship — здоровье, скорость, очередь): ракеты, бомбёжка, против подземных и дирижаблей").push("gunship_boss");
        gunCruise = BUILDER.comment("Высота полёта над землёй, блоки").defineInRange("cruiseHeight", 24.0, 6.0, 96.0);
        gunMissileCooldown = BUILDER.comment("Ракеты: перезарядка, тики").defineInRange("missileCooldownTicks", 120, 10, 2400);
        gunMissileCount = BUILDER.comment("Ракет за пуск").defineInRange("missileCount", 2, 1, 16);
        gunMissileLifetime = BUILDER.comment("Время жизни ракеты, тики").defineInRange("missileLifetimeTicks", 140, 20, 1200);
        gunMissileDamage = BUILDER.comment("Урон ракеты при прямом попадании").defineInRange("missileDamage", 8.0, 0.0, 1000.0);
        gunMissilePower = BUILDER.comment("Сила взрыва ракеты (TNT = 4); в воде ракета взрывается сразу").defineInRange("missilePower", 2.5, 0.0, 8.0);
        gunMissileSpeed = BUILDER.comment("Скорость ракеты, блоки за тик").defineInRange("missileSpeed", 1.2, 0.1, 10.0);
        gunMissileTurn = BUILDER.comment("Поворот ракеты к цели за тик, градусы").defineInRange("missileTurnDegrees", 7.0, 0.0, 180.0);
        gunMissileRange = BUILDER.comment("Дальность пуска, блоки").defineInRange("missileRange", 80.0, 4.0, 256.0);
        gunRunCooldown = BUILDER.comment("Бомбёжка: заход по линии раз в столько тиков").defineInRange("bombRunCooldownTicks", 400, 20, 12000);
        gunBombs = BUILDER.comment("Бомб за заход").defineInRange("bombsPerRun", 8, 1, 64);
        gunBombGap = BUILDER.comment("Пауза между бомбами, тики").defineInRange("bombGapTicks", 4, 1, 40);
        gunBombFuse = BUILDER.comment("Бомба взрывается через столько тиков после падения (1 с)").defineInRange("bombFuseTicks", 20, 1, 200);
        gunBombPower = BUILDER.comment("Сила взрыва бомбы (TNT = 4; блоки ломает только при vivaArmyGriefing)").defineInRange("bombPower", 4.0, 0.0, 8.0);
        gunRunHeight = BUILDER.comment("Высота захода над землёй, блоки").defineInRange("bombRunHeight", 20.0, 6.0, 96.0);
        gunRunLength = BUILDER.comment("Длина захода (линия через цель), блоки").defineInRange("bombRunLength", 48.0, 8.0, 256.0);
        gunShaftInterval = BUILDER.comment("Против игрока под землёй: бомба в одну точку над ним раз в столько тиков").defineInRange("shaftIntervalTicks", 40, 5, 1200);
        gunShipPadding = BUILDER.comment("Против дирижабля (корабль Sable): кружит на таком расстоянии от его края, блоки").defineInRange("airshipPadding", 14.0, 2.0, 96.0);
        gunBossBar = BUILDER.comment("Полоса здоровья видна игрокам в этом радиусе, блоки").defineInRange("bossBarRange", 96.0, 8.0, 512.0);
        BUILDER.pop();

        for (dev.rezus.vivacore.army.MachineType t : dev.rezus.vivacore.army.MachineType.values()) {
            BUILDER.push(t.id);
            MACHINES.put(t, new Machine(
                    BUILDER.comment("Здоровье (полусердца)").defineInRange("maxHealth", t.defaultHealth, 1.0, 4096.0),
                    BUILDER.comment("Скорость (наземные — movement_speed, летающие — flying_speed)").defineInRange("speed", t.defaultSpeed, 0.0, 4.0),
                    BUILDER.comment("Броня (атрибут armor)").defineInRange("armor", t.defaultArmor, 0.0, 30.0),
                    BUILDER.comment("Дистанция «огня»: на неё машина подходит к игроку, блоки").defineInRange("fireRange", t.defaultFireRange, 0.0, 128.0),
                    BUILDER.comment("Дальность обнаружения игрока, блоки").defineInRange("detectRange", t.defaultDetectRange, 0.0, 128.0),
                    BUILDER.comment("Урон выстрела (у роя — урон касания раз в 10 тиков)").defineInRange("damage", weaponDefault(t, 0), 0.0, 1000.0),
                    BUILDER.comment("Перезарядка между очередями, тики").defineInRange("cooldownTicks", (int) weaponDefault(t, 1), 1, 1200),
                    BUILDER.comment("Выстрелов в очереди").defineInRange("burst", (int) weaponDefault(t, 2), 1, 50),
                    BUILDER.comment("Пауза между выстрелами очереди, тики").defineInRange("burstGapTicks", (int) weaponDefault(t, 3), 1, 100),
                    BUILDER.comment("Разброс, градусы").defineInRange("spreadDegrees", weaponDefault(t, 4), 0.0, 45.0),
                    BUILDER.comment("Скорость снаряда, блоки за тик").defineInRange("projectileSpeed", weaponDefault(t, 5), 0.1, 10.0)));
            SIZES.put(t, new MachineSize(
                    BUILDER.comment("Масштаб модели (и позиций стволов) — задача 11").defineInRange("scale", t.defaultScale(), 0.1, 16.0),
                    BUILDER.comment("Ширина хитбокса, блоки").defineInRange("hitboxWidth", t.defaultHitbox()[0], 0.1, 40.0),
                    BUILDER.comment("Высота хитбокса, блоки").defineInRange("hitboxHeight", t.defaultHitbox()[1], 0.1, 40.0)));
            if (t == dev.rezus.vivacore.army.MachineType.HELICOPTER) {
                BUILDER.comment("Ракеты (взрывные; при выключенном vivaArmyGriefing — сквозные)").push("rockets");
                heliRocket[0] = BUILDER.defineInRange("damage", 10.0, 0.0, 1000.0);
                heliRocketCd[0] = BUILDER.comment("тики").defineInRange("cooldownTicks", 120, 1, 2400);
                heliRocket[1] = BUILDER.comment("сила взрыва (TNT = 4)").defineInRange("explosionPower", 2.0, 0.0, 8.0);
                heliRocket[2] = BUILDER.defineInRange("speed", 1.6, 0.1, 10.0);
                BUILDER.pop();
                BUILDER.comment("Полёт и обстрел с высоты. Скорость — army.helicopter.speed, блоки за тик").push("flight");
                heli[0] = BUILDER.comment("Высота над землёй, блоки").defineInRange("cruiseHeight", 26.0, 4.0, 128.0);
                heli[1] = BUILDER.comment("Радиус круга вокруг цели, блоки").defineInRange("orbitRadius", 20.0, 4.0, 64.0);
                heli[2] = BUILDER.comment("Радиус облёта точки появления, когда цели нет, блоки").defineInRange("patrolRadius", 32.0, 4.0, 128.0);
                heli[3] = BUILDER.comment("Стреляет с такой дистанции, блоки (если fireRange больше — берётся он)").defineInRange("attackRange", 56.0, 8.0, 128.0);
                heli[4] = BUILDER.comment("Замечает врагов на такой дистанции, блоки (если detectRange больше — берётся он)").defineInRange("searchRange", 64.0, 8.0, 128.0);
                heli[5] = BUILDER.comment("Скорость набора высоты, блоки за тик").defineInRange("climbSpeed", 0.35, 0.05, 2.0);
                heli[6] = BUILDER.comment("Разброс пулемёта = spreadDegrees × это: с высоты цель дальше").defineInRange("spreadFactor", 0.35, 0.0, 4.0);
                heli[7] = BUILDER.comment("Высота захода над целью = cruiseHeight × это").defineInRange("runHeightFactor", 0.65, 0.2, 1.0);
                heliRun[0] = BUILDER.comment("Раз в столько тиков — заход прямо над целью").defineInRange("runIntervalTicks", 200, 40, 12000);
                BUILDER.pop();
            }
            if (t == dev.rezus.vivacore.army.MachineType.TANK) {
                tankPower[0] = BUILDER.comment("Сила взрыва снаряда (TNT = 4)").defineInRange("explosionPower", 3.0, 0.0, 8.0);
            }
            if (t == dev.rezus.vivacore.army.MachineType.INFANTRY_HEAVY) {
                heavyShield[0] = BUILDER.comment("Щит: множитель урона спереди (со спины — полный)").defineInRange("frontDamageMultiplier", 0.3, 0.0, 1.0);
                heavyShield[1] = BUILDER.comment("Щит: полуширина сектора «спереди», градусы").defineInRange("shieldHalfAngle", 60.0, 0.0, 180.0);
            }
            if (t == dev.rezus.vivacore.army.MachineType.SNIPER) {
                sniperLaser[0] = BUILDER.comment("За сколько тиков до выстрела виден красный луч на цель").defineInRange("laserTicks", 30, 1, 200);
            }
            if (t == dev.rezus.vivacore.army.MachineType.CORE_GUARDIAN) {
                BUILDER.comment("Страж ядра: залп из пушки (damage/cooldownTicks/burst выше), удар об землю вблизи, ракеты по летящим, три фазы").push("guardian");
                guardD[0] = BUILDER.comment("Удар об землю: цель ближе этого по горизонтали, блоки").defineInRange("slamRange", 5.0, 1.0, 32.0);
                guardD[1] = BUILDER.comment("Удар: радиус, блоки").defineInRange("slamRadius", 5.5, 1.0, 32.0);
                guardD[2] = BUILDER.comment("Удар: урон").defineInRange("slamDamage", 14.0, 0.0, 1000.0);
                guardD[3] = BUILDER.comment("Удар: отбрасывание").defineInRange("slamKnockback", 1.3, 0.0, 8.0);
                guardD[4] = BUILDER.comment("Сила взрыва снаряда пушки (TNT = 4; ломает блоки только при vivaArmyGriefing)").defineInRange("shellPower", 2.0, 0.0, 8.0);
                guardD[5] = BUILDER.comment("Ракета по летящей цели: урон").defineInRange("missileDamage", 8.0, 0.0, 1000.0);
                guardD[6] = BUILDER.comment("Не уходит от места появления дальше этого, блоки").defineInRange("leash", 20.0, 4.0, 128.0);
                guardD[7] = BUILDER.comment("Фаза 2 — здоровье ниже этой доли (щиты раскрыты, залпы чаще и длиннее, зовёт подмогу)").defineInRange("phase2", 0.66, 0.0, 1.0);
                guardD[8] = BUILDER.comment("Фаза 3 — здоровье ниже этой доли (ядро открыто: быстрее, перезарядки вдвое короче)").defineInRange("phase3", 0.33, 0.0, 1.0);
                guardD[9] = BUILDER.comment("В фазе 2 зовёт машины ОРИОНа в этом радиусе, блоки").defineInRange("callRange", 64.0, 0.0, 256.0);
                guardI[0] = BUILDER.comment("Удар: замах, тики (под анимацию attack_slam)").defineInRange("slamWindupTicks", 14, 1, 100);
                guardI[1] = BUILDER.comment("Удар: перезарядка, тики").defineInRange("slamCooldownTicks", 60, 1, 2400);
                guardI[2] = BUILDER.comment("Ракета по летящей цели: перезарядка, тики").defineInRange("missileCooldownTicks", 80, 1, 2400);
                guardI[3] = BUILDER.comment("Ракета: время жизни, тики").defineInRange("missileLifetimeTicks", 120, 20, 1200);
                BUILDER.pop();
            }
            if (t == dev.rezus.vivacore.army.MachineType.MECH_TITAN) {
                // номера в «09 Тесты» нет — проверка: TitanGameTests
                BUILDER.comment("Луч: зарядка со звуком, потом луч бьёт в последнее место, где титан видел цель (через блоки)").push("beam");
                titanI[0] = BUILDER.comment("Зарядка, тики (5 с)").defineInRange("chargeTicks", 100, 1, 1200);
                titanI[1] = BUILDER.comment("Сколько тиков луч горит и наносит урон (3 с)").defineInRange("fireTicks", 60, 1, 1200);
                titanI[2] = BUILDER.comment("Перезарядка после луча, тики (20 с)").defineInRange("cooldownTicks", 400, 1, 12000);
                titanI[3] = BUILDER.comment("Урон лучом раз в столько тиков").defineInRange("hitIntervalTicks", 10, 1, 100);
                titanD[0] = BUILDER.comment("Урон за одно попадание луча всем, кроме игроков").defineInRange("damage", 20.0, 0.0, 1000.0);
                titanPlayerShare = BUILDER.comment("Игроку: какую долю его полного здоровья луч снимает за секунду, мимо брони и неуязвимости после удара").defineInRange("playerSharePerSecond", 1 / 3.0, 0.0, 20.0);
                titanD[1] = BUILDER.comment("Радиус луча, блоки").defineInRange("radius", 1.5, 0.1, 8.0);
                titanD[2] = BUILDER.comment("Дальность: дальше этого титан не заряжает луч, а идёт к цели, блоки").defineInRange("range", 96.0, 4.0, 256.0);
                titanD[3] = BUILDER.comment("Насколько луч уходит дальше точки прицела, блоки").defineInRange("overshoot", 8.0, 0.0, 64.0);
                BUILDER.pop();
                BUILDER.comment("Залп самонаводящихся ракет (взрыв по правилу vivaArmyGriefing)").push("missiles");
                titanI[4] = BUILDER.comment("Ракет в залпе").defineInRange("count", 6, 1, 32);
                titanI[5] = BUILDER.comment("Пауза между пусками, тики").defineInRange("intervalTicks", 4, 1, 40);
                titanI[6] = BUILDER.comment("Перезарядка залпа, тики").defineInRange("cooldownTicks", 300, 1, 12000);
                titanI[7] = BUILDER.comment("Время жизни ракеты, тики").defineInRange("lifetimeTicks", 200, 20, 1200);
                titanI[10] = BUILDER.comment("Первые тики ракета летит вверх, потом наводится").defineInRange("homingDelayTicks", 6, 0, 100);
                titanD[4] = BUILDER.comment("Урон при прямом попадании").defineInRange("damage", 6.0, 0.0, 1000.0);
                titanD[5] = BUILDER.comment("Сила взрыва (TNT = 4)").defineInRange("explosionPower", 2.0, 0.0, 8.0);
                titanD[6] = BUILDER.comment("Скорость, блоки за тик").defineInRange("speed", 1.1, 0.1, 10.0);
                titanD[7] = BUILDER.comment("Поворот к цели за тик, градусы").defineInRange("turnDegrees", 9.0, 0.0, 180.0);
                titanD[18] = BUILDER.comment("Дальность пуска, блоки").defineInRange("range", 80.0, 4.0, 256.0);
                BUILDER.pop();
                BUILDER.comment("Топот: удар ногой в землю, если цель рядом и на земле").push("stomp");
                titanI[8] = BUILDER.comment("Замах до удара, тики (под анимацию stomp)").defineInRange("windupTicks", 14, 1, 100);
                titanI[9] = BUILDER.comment("Перезарядка, тики").defineInRange("cooldownTicks", 80, 1, 2400);
                titanD[8] = BUILDER.comment("Цель ближе этого (по горизонтали от центра) — топот, блоки").defineInRange("triggerRange", 10.0, 1.0, 64.0);
                titanD[9] = BUILDER.comment("Радиус удара от ноги, блоки").defineInRange("radius", 8.0, 1.0, 32.0);
                titanD[10] = BUILDER.comment("Урон").defineInRange("damage", 16.0, 0.0, 1000.0);
                titanD[11] = BUILDER.comment("Отбрасывание").defineInRange("knockback", 1.4, 0.0, 8.0);
                BUILDER.pop();
                BUILDER.comment("Пулемёт — только по летящим целям (урон, очередь, разброс — поля army.mech_titan выше)").push("gun");
                titanD[12] = BUILDER.comment("Цель «летит», если она выше земли на столько блоков (или на элитрах, в полёте, в летящем транспорте)").defineInRange("flyingHeight", 4.0, 1.0, 64.0);
                titanD[17] = BUILDER.comment("Дальность пулемёта, блоки").defineInRange("range", 96.0, 4.0, 256.0);
                BUILDER.pop();
                titanD[13] = BUILDER.comment("Громкость звуков титана (1 = 16 блоков слышимости)").defineInRange("soundVolume", 8.0, 0.0, 32.0);
                titanD[14] = BUILDER.comment("На какую высоту шагает без прыжка, блоки").defineInRange("stepHeight", 3.0, 0.5, 10.0);
                titanD[19] = BUILDER.comment("Упёрся в скалу: ломает перед собой блоки не прочнее этого (камень 1,5, булыжник 2, глубинный сланец 3; только при vivaArmyGriefing). Лес, листву, стекло и рыхлую землю ломает всегда").defineInRange("crushHardness", 2.0, 0.0, 50.0);
                titanI[11] = BUILDER.comment("Не больше стольких блоков за раз (против лагов)").defineInRange("crushPerTick", 64, 1, 4096);
                titanD[15] = BUILDER.comment("Обидчика преследует на такой дистанции, блоки").defineInRange("pursuitRange", 160.0, 16.0, 512.0);
                titanD[16] = BUILDER.comment("Полоса здоровья видна игрокам в этом радиусе, блоки").defineInRange("bossBarRange", 96.0, 16.0, 512.0);
            }
            if (t == dev.rezus.vivacore.army.MachineType.SWARM_UNIT) {
                swarmRadius[0] = BUILDER.comment("Насколько дальше хитбокса роя бьют наниты, блоки").defineInRange("auraRadius", 0.5, 0.0, 8.0);
                swarmChase[0] = BUILDER.comment("Во столько раз быстрее рой гонится за летящим").defineInRange("airChase", 2.2, 1.0, 8.0);
            }
            BUILDER.pop();
        }
        HELI_CRUISE_HEIGHT = heli[0];
        HELI_ORBIT_RADIUS = heli[1];
        HELI_PATROL_RADIUS = heli[2];
        HELI_ATTACK_RANGE = heli[3];
        HELI_SEARCH_RANGE = heli[4];
        HELI_CLIMB_SPEED = heli[5];
        HELI_SPREAD_FACTOR = heli[6];
        HELI_RUN_HEIGHT_FACTOR = heli[7];
        HELI_RUN_INTERVAL = heliRun[0];
        HELI_ROCKET_DAMAGE = heliRocket[0];
        HELI_ROCKET_POWER = heliRocket[1];
        HELI_ROCKET_SPEED = heliRocket[2];
        HELI_ROCKET_COOLDOWN = heliRocketCd[0];
        TANK_SHELL_POWER = tankPower[0];
        HEAVY_FRONT_MULTIPLIER = heavyShield[0];
        HEAVY_SHIELD_ANGLE = heavyShield[1];
        SNIPER_LASER_TICKS = sniperLaser[0];
        SWARM_AURA_RADIUS = swarmRadius[0];
        BUILDER.pop();
    }

    // --- orion: лаборатория ОРИОНа и обломки корабля (заметка «17 Три стороны конфликта», тест 34) ---
    public static final ModConfigSpec.ConfigValue<String> ORION_ACCESS_CODE;
    public static final ModConfigSpec.DoubleValue ORION_ATTEMPT_COOLDOWN;
    public static final ModConfigSpec.BooleanValue ORION_GIVE_NOTE;
    private static final ModConfigSpec.IntValue ORION_FINALE_STAGE;
    public static final ModConfigSpec.DoubleValue ORION_TERMINAL_REACH;
    public static final ModConfigSpec.IntValue ORION_EMERGENCY_LIGHT;
    public static final ModConfigSpec.IntValue ORION_DOOR_SLIDE_TICKS;
    public static final ModConfigSpec.BooleanValue ORION_DOOR_SLIDES_DOWN;

    static {
        BUILDER.comment("Лаборатория ОРИОНа").push("orion");
        ORION_ACCESS_CODE = BUILDER
                .comment("Код доступа в терминале лаборатории. Сравнивается строго: регистр и пробелы важны")
                .define("accessCode", "alpha-9G483#67");
        ORION_ATTEMPT_COOLDOWN = BUILDER
                .comment("Пауза между попытками ввода кода, секунды")
                .defineInRange("attemptCooldownSeconds", 1.0, 0.0, 3600.0);
        ORION_GIVE_NOTE = BUILDER
                .comment("Выдавать записку с кодом каждому игроку при первом входе")
                .define("giveNoteOnFirstJoin", true);
        ORION_FINALE_STAGE = BUILDER
                .comment("С какой стадии сервера можно закончить Этап 1: терминал принимает код, Прото-разум просыпается. 1 — без замка")
                .defineInRange("finaleStage", 4, 1, 5);
        ORION_TERMINAL_REACH = BUILDER
                .comment("Запас дальности (в блоках) сверх обычной дальности руки для ввода кода")
                .defineInRange("terminalReachBuffer", 1.0, 0.0, 16.0);
        ORION_EMERGENCY_LIGHT = BUILDER
                .comment("Уровень света аварийных светильников (0–15)")
                .defineInRange("emergencyLightLevel", 12, 0, 15);
        ORION_DOOR_SLIDE_TICKS = BUILDER
                .comment("За сколько тиков створка двери ОРИОНа уезжает или возвращается")
                .defineInRange("doorSlideTicks", 10, 1, 200);
        ORION_DOOR_SLIDES_DOWN = BUILDER
                .comment("Створка уезжает вниз (true) или вверх (false)")
                .define("doorSlidesDown", false);
        BUILDER.pop();
    }

    // --- structures, zones, protection: постройки, зоны влияния, защита (заметка «17 Три стороны конфликта», тесты 31, 32, 34) ---
    public static final ModConfigSpec.BooleanValue STRUCTURES_AUTO_PLACE;
    public static final ModConfigSpec.DoubleValue STRUCTURES_DISTANCE;
    public static final ModConfigSpec.DoubleValue STRUCTURES_ANGLE_SHIFT;
    public static final ModConfigSpec.DoubleValue STRUCTURES_ANGLE_STEP;
    public static final ModConfigSpec.DoubleValue STRUCTURES_DISTANCE_SHIFT;
    public static final ModConfigSpec.DoubleValue STRUCTURES_DISTANCE_STEP;
    public static final ModConfigSpec.IntValue STRUCTURES_LAND_RADIUS;
    public static final ModConfigSpec.IntValue STRUCTURES_LAND_GRID;
    public static final ModConfigSpec.DoubleValue STRUCTURES_ISLAND_FACTOR;
    public static final ModConfigSpec.IntValue STRUCTURES_CRASH_SEARCH;
    public static final ModConfigSpec.IntValue STRUCTURES_TREE_MARGIN;
    public static final ModConfigSpec.IntValue STRUCTURES_TREE_HEIGHT;
    public static final ModConfigSpec.IntValue STRUCTURES_EDGE_BLEND;
    public static final ModConfigSpec.IntValue STRUCTURES_EDGE_SLOPE;
    public static final ModConfigSpec.IntValue STRUCTURES_EDGE_INNER;
    public static final ModConfigSpec.IntValue STRUCTURES_FOUNDATION_DEPTH;
    public static final ModConfigSpec.ConfigValue<String> STRUCTURES_FOUNDATION_BLOCK;
    public static final ModConfigSpec.IntValue STRUCTURES_CLEAR_ABOVE;
    public static final ModConfigSpec.IntValue STRUCTURES_PREPARE_DISTANCE;
    public static final ModConfigSpec.BooleanValue STRUCTURES_CRASH_SPAWN_RADIUS_ZERO;
    public static final ModConfigSpec.ConfigValue<String> STRUCTURES_GUARDIAN;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> STRUCTURES_GUARDS;

    public static final ModConfigSpec.BooleanValue GARRISON_ENABLED, GARRISON_ROAD;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> GARRISON_ROSTER, GARRISON_ROAD_DRONES, GARRISON_ROAD_PATROL;
    public static final ModConfigSpec.IntValue GARRISON_PER_DAY, GARRISON_RELEASE_SECONDS, GARRISON_ALARM_DELAY, GARRISON_TANK_DISTANCE, GARRISON_INFANTRY_DISTANCE, GARRISON_ROAD_INTERVAL;
    public static final ModConfigSpec.DoubleValue GARRISON_ACTIVATE, GARRISON_RELEASE, GARRISON_HELI_RADIUS, GARRISON_ROAD_CHANCE, GARRISON_DRONE_DISTANCE, GARRISON_PATROL_DISTANCE;

    public static final ModConfigSpec.BooleanValue ZONES_ENABLED;
    public static final ModConfigSpec.DoubleValue ZONES_CORE_RADIUS;
    public static final ModConfigSpec.DoubleValue ZONES_RADIUS;
    public static final ModConfigSpec.DoubleValue ZONES_DROP_PER_1000;
    public static final ModConfigSpec.DoubleValue ZONES_GUARD_CHANCE;
    public static final ModConfigSpec.IntValue ZONES_FULL_STAGE;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> ZONES_LAB_COMPOSITION;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> ZONES_INFECTION_STUB;
    public static final ModConfigSpec.DoubleValue NEXUS_HEALTH;
    public static final ModConfigSpec.IntValue ZHIVA_SPACE_GAP;
    public static final ModConfigSpec.BooleanValue BREAKER_ENABLED;
    public static final ModConfigSpec.DoubleValue BREAKER_STRIKE;
    public static final ModConfigSpec.DoubleValue BREAKER_LIMIT;
    public static final ModConfigSpec.IntValue BREAKER_SECONDS;
    public static final ModConfigSpec.IntValue BREAKER_RADIUS;
    public static final ModConfigSpec.IntValue BREAKER_DEPTH;
    public static final ModConfigSpec.IntValue BREAKER_CLEAR;
    public static final ModConfigSpec.BooleanValue PLANETS_ENABLED;
    public static final ModConfigSpec.BooleanValue PLANETS_LAUNCH;
    public static final ModConfigSpec.BooleanValue FRONT_STARVE;
    public static final ModConfigSpec.IntValue PLANETS_STAGE;
    public static final ModConfigSpec.DoubleValue PLANETS_REGROW_DAYS;
    public static final ModConfigSpec.DoubleValue PLANETS_REGROW_TELL;
    public static final ModConfigSpec.DoubleValue PLANETS_SCORE_DISTANCE;
    public static final ModConfigSpec.IntValue PLANETS_SPAWN_MIN;
    public static final ModConfigSpec.IntValue PLANETS_SPAWN_MAX;
    public static final ModConfigSpec.IntValue PLANETS_SPAWNS;
    public static final ModConfigSpec.DoubleValue PLANETS_LANDING_SAFE;
    public static final ModConfigSpec.IntValue PLANETS_LANDING_SAFE_SECONDS;
    public static final ModConfigSpec.IntValue PLANETS_CALAMITY_WARNING;
    public static final ModConfigSpec.IntValue PLANETS_CALAMITY_MIN;
    public static final ModConfigSpec.IntValue PLANETS_CALAMITY_MAX;
    public static final ModConfigSpec.IntValue PLANETS_CALAMITY_NEAR;
    public static final ModConfigSpec.IntValue PLANETS_CALAMITY_LOST;
    public static final ModConfigSpec.IntValue PLANETS_CALAMITY_BACK_MIN;
    public static final ModConfigSpec.IntValue PLANETS_CALAMITY_BACK_MAX;
    public static final ModConfigSpec.DoubleValue PLANETS_HEARTH_POINTS;
    public static final ModConfigSpec.IntValue PLANETS_HEARTH_GUARD;
    public static final ModConfigSpec.IntValue PLANETS_FIRST_HEARTH_MIN;
    public static final ModConfigSpec.IntValue PLANETS_FIRST_HEARTH_MAX;
    public static final ModConfigSpec.DoubleValue PLANETS_AIR_POINTS;
    public static final ModConfigSpec.IntValue PLANETS_AIR_MAX;
    public static final ModConfigSpec.IntValue PLANETS_AIR_SECONDS;
    public static final ModConfigSpec.IntValue PLANETS_AIR_BLOCKS;
    public static final ModConfigSpec.DoubleValue PLANETS_AIR_QUIET;
    public static final ModConfigSpec.IntValue PLANETS_RETURN_SECONDS;
    public static final ModConfigSpec.DoubleValue PLANETS_FUEL_RESERVE;
    public static final ModConfigSpec.IntValue PLANETS_SUIT_OXYGEN;
    public static final ModConfigSpec.DoubleValue PLANETS_SUIT_DURABILITY;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> PLANETS_POINTS;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> PLANETS_NO_SCORE;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> PLANETS_OPEN;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> PLANETS_RETURN_FROM;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> BOSS_MIN_MINUTES;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> EVENT_REWARDS;
    public static final ModConfigSpec.IntValue BOSS_BURST;
    public static final ModConfigSpec.DoubleValue BOSS_RADIUS;
    public static final ModConfigSpec.DoubleValue FRONT_REST;
    public static final ModConfigSpec.DoubleValue FRONT_START;
    public static final ModConfigSpec.DoubleValue FRONT_PER_DAY;
    public static final ModConfigSpec.DoubleValue FRONT_MAX;
    public static final ModConfigSpec.DoubleValue FRONT_SPAWN_SAFE;
    public static final ModConfigSpec.DoubleValue FRONT_SPAWN_SHARE;
    public static final ModConfigSpec.DoubleValue FRONT_EDGE_SHARE;
    public static final ModConfigSpec.DoubleValue FRONT_FAR_SHARE;
    public static final ModConfigSpec.IntValue FRONT_MOBS_PER_PLAYER;
    public static final ModConfigSpec.BooleanValue DWELLERS_ENABLED;
    public static final ModConfigSpec.IntValue DWELLERS_REACH, DWELLERS_AWAY, DWELLERS_AREA, DWELLERS_MIN, DWELLERS_MAX, DWELLERS_REFILL, DWELLERS_REFILL_SECONDS;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> DWELLERS_LAB_MOBS, DWELLERS_EXCEPT;
    public static final ModConfigSpec.IntValue FRONT_HEARTH_SECONDS;
    public static final ModConfigSpec.IntValue FRONT_HEARTHS_NEAR;
    public static final ModConfigSpec.IntValue FRONT_HEARTH_MIN;
    public static final ModConfigSpec.IntValue FRONT_HEARTH_MAX;
    public static final ModConfigSpec.DoubleValue FRONT_HEARTH_PUSH;
    public static final ModConfigSpec.IntValue FRONT_HORDE_STAGE;
    public static final ModConfigSpec.IntValue FRONT_HORDE_MINUTES;
    public static final ModConfigSpec.IntValue FRONT_HORDE_COUNT;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> FRONT_MOBS;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> FRONT_HORDE_MOBS;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> FRONT_GROWTH;

    public static final ModConfigSpec.BooleanValue PROTECTION_ENABLED;
    public static final ModConfigSpec.IntValue PROTECTION_MARGIN;
    public static final ModConfigSpec.IntValue PROTECTION_OP_LEVEL;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> PROTECTION_STRUCTURES;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> PROTECTION_NO_TELEPORT;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> PROTECTION_SPORE_NAMESPACES;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> PROTECTION_GUARD_TYPES;
    public static final ModConfigSpec.IntValue SPORE_OPEN_STAGE;
    public static final ModConfigSpec.IntValue SKIES_RAID_STAGE;

    static {
        BUILDER.comment("Три постройки: жилой отсек у спавна, лаборатория ОРИОНа, место падения капсулы (тест 31)").push("structures");
        STRUCTURES_AUTO_PLACE = BUILDER.comment("Ставить постройки самому: отсек — при первом запуске мира, лабораторию и Нексус — когда",
                "их область впервые загрузилась. false — только командой /viva test sites place").define("autoPlace", true);
        STRUCTURES_DISTANCE = BUILDER.comment("Расстояние от спавна до лаборатории и до Нексуса, блоки").defineInRange("distance", 30000.0, 0.0, 1.0e6);
        STRUCTURES_ANGLE_SHIFT = BUILDER.comment("Поиск суши: сдвиг угла до ±, градусы").defineInRange("searchAngleDegrees", 20.0, 0.0, 180.0);
        STRUCTURES_ANGLE_STEP = BUILDER.comment("Поиск суши: шаг угла, градусы").defineInRange("searchAngleStepDegrees", 2.0, 0.1, 90.0);
        STRUCTURES_DISTANCE_SHIFT = BUILDER.comment("Поиск суши: сдвиг расстояния до ±, блоки").defineInRange("searchDistance", 1000.0, 0.0, 1.0e5);
        STRUCTURES_DISTANCE_STEP = BUILDER.comment("Поиск суши: шаг расстояния, блоки").defineInRange("searchDistanceStep", 100.0, 1.0, 1.0e5);
        STRUCTURES_LAND_RADIUS = BUILDER.comment("Поиск суши (задача 9): суша нужна по всей площади постройки и ещё на столько блоков вокруг",
                "(не океан, не река, не пляж)").defineInRange("landMargin", 16, 0, 512);
        STRUCTURES_LAND_GRID = BUILDER.comment("Поиск суши: шаг сетки точек шума биомов по площади, блоки (меньше — точнее и дольше)")
                .defineInRange("landGridStep", 8, 1, 64);
        STRUCTURES_ISLAND_FACTOR = BUILDER.comment("Поиск суши: остров (связная суша вокруг точки) должен быть не меньше площади постройки × это")
                .defineInRange("islandFactor", 2.0, 0.0, 100.0);
        STRUCTURES_CRASH_SEARCH = BUILDER.comment("Аварийный отсек (задача 17, тест 31): спавн мира над водой или у берега — ищем ближайшее место на суше",
                "в квадрате ± столько блоков от спавна (та же проверка, что у лаборатории). 0 — ставить прямо на спавн, как раньше")
                .defineInRange("crashSearchRadius", 192, 0, 2048);
        STRUCTURES_TREE_MARGIN = BUILDER.comment("Деревья (задача 17, тест 31): перед установкой постройки стволы, листва и большие грибы убираются в коробке",
                "и на столько блоков вокруг (иначе дерево растёт сквозь корпус). Листва снаружи, оставшаяся без ствола, опадёт сама. 0 — не убирать")
                .defineInRange("treeClearMargin", 4, 0, 32);
        STRUCTURES_TREE_HEIGHT = BUILDER.comment("Деревья: до какой высоты над верхом коробки убирать, блоки")
                .defineInRange("treeClearHeight", 24, 0, 128);
        STRUCTURES_FOUNDATION_DEPTH = BUILDER.comment("Насколько глубоко ставить столбы фундамента под постройкой до земли (обрыв, склон), блоки")
                .defineInRange("foundationMaxDepth", 64, 0, 256);
        STRUCTURES_EDGE_BLEND = BUILDER.comment("Края (задача 9): ширина полосы вокруг постройки, где земля плавно сводится к местности, блоки")
                .defineInRange("edgeBlend", 6, 0, 32);
        STRUCTURES_EDGE_SLOPE = BUILDER.comment("Края: склон не круче стольких блоков высоты на блок от края").defineInRange("edgeSlope", 2, 1, 8);
        STRUCTURES_EDGE_INNER = BUILDER.comment("Края: на столько блоков внутрь постройки природная земля (не постройка) неровно сдвигается к местности")
                .defineInRange("edgeInner", 2, 0, 8);
        STRUCTURES_FOUNDATION_BLOCK = BUILDER.comment("Чем засыпать пустоты под постройкой").define("foundationBlock", "minecraft:stone");
        STRUCTURES_CLEAR_ABOVE = BUILDER.comment("Над постройкой (где её верх — воздух) убрать нависающий грунт на столько блоков вверх").defineInRange("clearAboveDepth", 48, 0, 256);
        STRUCTURES_PREPARE_DISTANCE = BUILDER.comment("Лаборатория и Нексус: за сколько блоков до игрока начать грузить место в фоне.",
                "0 — только когда загрузится сам чанк постройки").defineInRange("prepareDistance", 600, 0, 4096);
        STRUCTURES_CRASH_SPAWN_RADIUS_ZERO = BUILDER.comment("После жилого отсека поставить правило spawnRadius = 0 (иначе новичок появляется",
                "в случайной точке в 10 блоках — на крыше или снаружи отсека)").define("crashSpawnRadiusZero", true);
        STRUCTURES_GUARDIAN = BUILDER.comment("Машина на метке vivacore:guardian (страж ядра)").define("guardianType", "core_guardian");
        STRUCTURES_GUARDS = BUILDER.comment("Машины на метках vivacore:guard — по кругу").defineListAllowEmpty("guardTypes",
                java.util.List.of("infantry_heavy", "infantry_light", "sniper"), () -> "", o -> o instanceof String);
        BUILDER.pop();

        BUILDER.comment("Постоянный гарнизон фабрики ОРИОНа (Н3): стоит на любой стадии и при army.enabled = false, лимиты армии его не касаются.",
                "Убитые запоминаются; команда /viva admin army garrison [restore]").push("garrison");
        GARRISON_ENABLED = BUILDER.comment("false — вместо гарнизона один раз ставятся structures.guardianType и guardTypes").define("enabled", true);
        GARRISON_ROSTER = BUILDER.comment("Состав: «машина=число»").defineListAllowEmpty("roster",
                java.util.List.of("core_guardian=1", "infantry_heavy=4", "infantry_light=6", "sniper=2", "tank=4", "helicopter=4", "gunship=1"),
                () -> "", o -> o instanceof String);
        GARRISON_PER_DAY = BUILDER.comment("Сколько убитых машин возвращается за игровой день").defineInRange("perDay", 1, 0, 100);
        GARRISON_ACTIVATE = BUILDER.comment("Машины встают на посты, когда игрок ближе этого к стенам, блоки").defineInRange("activateRange", 176.0, 32.0, 512.0);
        GARRISON_RELEASE = BUILDER.comment("Машины уходят на базу, когда все игроки дальше этого и боя нет, блоки").defineInRange("releaseRange", 256.0, 48.0, 1024.0);
        GARRISON_RELEASE_SECONDS = BUILDER.comment("…и столько секунд подряд").defineInRange("releaseSeconds", 30, 1, 3600);
        GARRISON_ALARM_DELAY = BUILDER.comment("«Табит» взлетает через столько секунд после начала боя").defineInRange("alarmDelaySeconds", 8, 1, 600);
        GARRISON_HELI_RADIUS = BUILDER.comment("Радиус облёта фабрики вертолётами, блоки").defineInRange("heliRadius", 52.0, 8.0, 128.0);
        GARRISON_TANK_DISTANCE = BUILDER.comment("Танки — в стольких блоках от стен").defineInRange("tankDistance", 16, 2, 96);
        GARRISON_INFANTRY_DISTANCE = BUILDER.comment("Пехота снаружи — в стольких блоках от стен").defineInRange("infantryDistance", 8, 1, 96);
        BUILDER.comment("Дорога к фабрике: одиночные дроны, ближе — патрули. Появляются рядом с игроком в пути").push("road");
        GARRISON_ROAD = BUILDER.define("enabled", true);
        GARRISON_ROAD_INTERVAL = BUILDER.comment("Проверка раз в столько секунд").defineInRange("intervalSeconds", 180, 5, 36000);
        GARRISON_ROAD_CHANCE = BUILDER.comment("Шанс встречи за проверку").defineInRange("chance", 0.6, 0.0, 1.0);
        GARRISON_DRONE_DISTANCE = BUILDER.comment("Одиночные дроны — ближе этого к фабрике, блоки").defineInRange("droneDistance", 15000.0, 0.0, 1.0e6);
        GARRISON_PATROL_DISTANCE = BUILDER.comment("Патрули — ближе этого, блоки").defineInRange("patrolDistance", 6000.0, 0.0, 1.0e6);
        GARRISON_ROAD_DRONES = BUILDER.defineListAllowEmpty("drones", java.util.List.of("scout_drone=1"), () -> "", o -> o instanceof String);
        GARRISON_ROAD_PATROL = BUILDER.defineListAllowEmpty("patrol", java.util.List.of("infantry_light=2", "infantry_heavy=1", "scout_drone=1"), () -> "", o -> o instanceof String);
        BUILDER.pop();
        BUILDER.pop();

        BUILDER.comment("Боссы падают не быстрее этого, чем бы их ни били (docs/knowledge/launch-numbers.md, «Сила боссов»)").push("bosses");
        BOSS_MIN_MINUTES = BUILDER.comment("сущность|минут вдвоём|минут впятером. minecraft:* — только босс из события")
                .defineListAllowEmpty("minMinutes", java.util.List.of("vivacore:mech_titan|5|4.2", "spore:proto|7|5.3",
                        "block_factorys_bosses:infernal_dragon|2.2|1.6", "block_factorys_bosses:sandworm|2.2|1.6", "block_factorys_bosses:yeti|1.5|1.1",
                        "vivacore:core_guardian|2.5|1.6", "vivacore:gunship|2|1.3", "minecraft:ravager|1.5|1.1"), () -> "",
                        o -> o instanceof String s && s.matches("[^|]+\\|\\s*[0-9]*\\.?[0-9]+\\s*\\|\\s*[0-9]*\\.?[0-9]+\\s*"));
        BOSS_BURST = BUILDER.comment("Запас урона, секунды: столько копится, пока босса не бьют").defineInRange("burstSeconds", 10, 1, 600);
        BOSS_RADIUS = BUILDER.comment("Игроки ближе этого считаются в бою, блоки").defineInRange("playerRadius", 128.0, 1.0, 1024.0);
        BUILDER.pop();
        BUILDER.comment("Зоны влияния вокруг ядер (тест 32): доля стороны = 100% − dropPer1000 × (расстояние ÷ 1000)").push("zones");
        ZONES_ENABLED = BUILDER.comment("Включены ли зоны").define("enabled", true);
        ZONES_CORE_RADIUS = BUILDER.comment("Ближе этого к ядру обычные мобы не появляются, блоки").defineInRange("coreRadius", 3000.0, 0.0, 1.0e5);
        ZONES_RADIUS = BUILDER.comment("Радиус большого круга, блоки (дальше — доля 0)").defineInRange("radius", 29500.0, 0.0, 1.0e6);
        ZONES_DROP_PER_1000 = BUILDER.comment("На сколько падает доля за 1000 блоков (0.0322 = 3,22%: у края круга 29 500 — около 5%)").defineInRange("dropPer1000", 0.0322, 0.0, 1.0);
        ZONES_GUARD_CHANCE = BUILDER.comment("До полной стадии: шанс моба стороны у ядра (охрана)").defineInRange("guardChance", 0.3, 0.0, 1.0);
        ZONES_FULL_STAGE = BUILDER.comment("С какой стадии сервера включаются большие круги (4 — «Понимание», латунь)").defineInRange("fullStage", 4, 1, 5);
        ZONES_LAB_COMPOSITION = BUILDER.comment("Сторона лаборатории: «до расстояния=тип|тип» по возрастанию; берётся первая строка,",
                "где расстояние до ядра ≤ числа, иначе последняя").defineListAllowEmpty("labComposition",
                java.util.List.of(LAB_COMPOSITION_DEFAULT.toArray(String[]::new)), () -> "", o -> o instanceof String);
        ZONES_INFECTION_STUB = BUILDER.comment("Сторона заражения, заглушка до Spore: какие заражённые машины ставить").defineListAllowEmpty("infectionStubTypes",
                java.util.List.of("scout_drone_infected", "infantry_light_infected"), () -> "", o -> o instanceof String);
        NEXUS_HEALTH = BUILDER.comment("Здоровье Прото-разума у Нексуса; 0 — как в самой Spore. Ставится, когда он встаёт").defineInRange("nexusHealth", 1000.0, 0.0, 1024.0);
        BUILDER.comment("Фронт заражения вокруг Нексуса (Н2)").push("front");
        FRONT_REST = BUILDER.comment("До открытия Spore её мобы живут только ближе этого к Нексусу, блоки").defineInRange("restRadius", 1000.0, 0.0, 100000.0);
        FRONT_START = BUILDER.comment("С какого радиуса фронт начинает расти; меньше него очаги его не отодвинут").defineInRange("startRadius", 1000.0, 0.0, 1000000.0);
        FRONT_PER_DAY = BUILDER.comment("На сколько блоков фронт растёт за игровой день (20 минут), пока кто-то в сети").defineInRange("perDay", 1000.0, 0.0, 1000000.0);
        FRONT_MAX = BUILDER.comment("Больше этого радиуса фронт не растёт").defineInRange("maxRadius", 60000.0, 0.0, 10000000.0);
        FRONT_SPAWN_SAFE = BUILDER.comment("Ближе этого к спавну блоки не заражаются и курганы не встают никогда").defineInRange("spawnSafe", 1000.0, 0.0, 1000000.0);
        FRONT_SPAWN_SHARE = BUILDER.comment("Доля заражённых среди враждебных мобов у спавна, когда фронт дошёл").defineInRange("spawnShare", 0.1, 0.0, 1.0);
        FRONT_EDGE_SHARE = BUILDER.comment("Наименьшая доля заражённых внутри фронта (к Нексусу растёт до 1 по zones.dropPer1000)").defineInRange("edgeShare", 0.05, 0.0, 1.0);
        FRONT_FAR_SHARE = BUILDER.comment("Наименьшая доля заражённых среди враждебных мобов внутри фронта дальше spawnSafe от спавна. Очаги считают по edgeShare")
                .defineInRange("farShare", 0.2, 0.0, 1.0);
        FRONT_STARVE = BUILDER.comment("Умирают ли заражённые внутри фронта и на планетах от голода, как в самой Spore (простые — за пять минут без добычи)").define("starve", false);
        FRONT_MOBS_PER_PLAYER = BUILDER.comment("Сколько мобов Spore на игрока в сети держит фронт; больше — новые не ставятся").defineInRange("mobsLimit", 20, 0, 1000); // до 30.12 — mobsPerPlayer 30: новое имя, чтобы число сменилось и в сохранённом конфиге
        FRONT_HEARTH_SECONDS = BUILDER.comment("Раз во сколько секунд у каждого игрока внутри фронта пробует встать очаг (шанс — доля заражения)").defineInRange("hearthSeconds", 180, 5, 86400);
        FRONT_HEARTHS_NEAR = BUILDER.comment("Больше стольких курганов рядом очаг не встаёт").defineInRange("hearthsNear", 2, 0, 100);
        FRONT_HEARTH_MIN = BUILDER.comment("Очаг не ближе этого к игроку").defineInRange("hearthMinDistance", 40, 8, 256);
        FRONT_HEARTH_MAX = BUILDER.comment("Очаг не дальше этого от игрока").defineInRange("hearthMaxDistance", 90, 8, 256);
        FRONT_HEARTH_PUSH = BUILDER.comment("На сколько блоков отступает фронт за уничтоженный очаг").defineInRange("hearthPush", 250.0, 0.0, 1000000.0);
        FRONT_HORDE_STAGE = BUILDER.comment("С какой стадии бывают орды (6 — только после отмены программы ОРИОНа)").defineInRange("hordeStage", 5, 1, 6);
        FRONT_HORDE_MINUTES = BUILDER.comment("Как часто орда, минуты; считается, только пока внутри фронта есть игрок").defineInRange("hordeMinutes", 25, 1, 1440);
        FRONT_HORDE_COUNT = BUILDER.comment("Сколько мобов в орде").defineInRange("hordeCount", 10, 0, 100);
        FRONT_MOBS = BUILDER.comment("Мобы фронта: «до расстояния от Нексуса=тип|тип» по возрастанию").defineListAllowEmpty("mobs",
                java.util.List.of("4000=spore:slasher|spore:leaper|spore:knight|spore:griefer|spore:inf_husk", "15000=spore:inf_human|spore:inf_villager|spore:inf_husk|spore:leaper|spore:slasher", "1000000=spore:inf_human|spore:inf_villager|spore:inf_husk"), () -> "", o -> o instanceof String);
        FRONT_HORDE_MOBS = BUILDER.comment("Мобы орды").defineListAllowEmpty("hordeMobs",
                java.util.List.of("spore:inf_human", "spore:inf_husk", "spore:slasher", "spore:leaper", "spore:knight"), () -> "", o -> o instanceof String);
        FRONT_GROWTH = BUILDER.comment("Растущее: стоит на месте и разносит заражение (клешню Inquisition превращает в блок останков); вне фронта и у спавна не встаёт").defineListAllowEmpty("growthTypes",
                java.util.List.of("spore:mound", "spore:hivetumor", "spore:umarmed", "spore:usurper", "spore:braurei", "spore:verva", "spore:delusioner", "spore:vigil", "spore:reconstructor", "spore:tendril", "spore:arena_tendril", "spore:proto", "spore:claw"), () -> "", o -> o instanceof String);
        BUILDER.pop();
        BUILDER.comment("Обитатели построек Spore и Spore Inquisition: один раз на постройку, когда игрок подошёл, со стадии protection.sporeOpenStage").push("dwellers");
        DWELLERS_ENABLED = BUILDER.comment("Заселять ли постройки").define("enabled", true);
        DWELLERS_REACH = BUILDER.comment("Как близко к постройке должен быть игрок, блоки").defineInRange("reach", 64, 8, 128);
        DWELLERS_AWAY = BUILDER.comment("Ближе этого к игроку никто не встаёт; на глазах — тоже").defineInRange("minDistance", 10, 0, 64);
        DWELLERS_AREA = BUILDER.comment("Один обитатель на столько блоков площади постройки").defineInRange("areaPerMob", 60, 1, 10000);
        DWELLERS_MIN = BUILDER.comment("Обитателей не меньше").defineInRange("min", 3, 0, 100);
        DWELLERS_MAX = BUILDER.comment("Обитателей не больше").defineInRange("max", 12, 0, 100);
        DWELLERS_REFILL = BUILDER.comment("В лабораториях (тег spore:laboratories) заражённые появляются снова, пока игрок рядом: сколько за раз; 0 — не появляются").defineInRange("labRefill", 2, 0, 20);
        DWELLERS_REFILL_SECONDS = BUILDER.comment("Как часто, секунды").defineInRange("labRefillSeconds", 30, 2, 3600);
        DWELLERS_LAB_MOBS = BUILDER.comment("Кто живёт в лабораториях: «тип|вес», список самой Spore").defineListAllowEmpty("labMobs",
                java.util.List.of("spore:inf_hazmat|70", "spore:saugling|15", "spore:inebriater|30", "spore:chemist|30", "spore:conductor|30", "spore:plagued|15", "spore:lacerator|20", "spore:biobloob|10"),
                () -> "", o -> o instanceof String t && t.matches("[a-z0-9_.-]+:[a-z0-9_./-]+\\|[0-9]{1,6}"));
        DWELLERS_EXCEPT = BUILDER.comment("Какие постройки не трогать: арена и финал Inquisition").defineListAllowEmpty("except",
                java.util.List.of("inqui:arena", "inqui:entrance", "inqui:fin_villa"), () -> "", o -> o instanceof String);
        BUILDER.pop();
        BUILDER.pop();

        BUILDER.comment("Защита построек (тест 34): коробка шаблона + отступ").push("protection");
        PROTECTION_ENABLED = BUILDER.comment("Включена ли защита").define("enabled", true);
        PROTECTION_MARGIN = BUILDER.comment("Отступ от коробки шаблона со всех сторон, блоки").defineInRange("margin", 4, 0, 64);
        PROTECTION_OP_LEVEL = BUILDER.comment("Уровень оператора, которому в творческом режиме можно строить в постройках").defineInRange("opPermissionLevel", 2, 0, 4);
        PROTECTION_STRUCTURES = BUILDER.comment("Какие постройки защищены: crash, lab, nexus").defineListAllowEmpty("structures",
                java.util.List.of("crash", "lab", "nexus"), () -> "", o -> o instanceof String);
        PROTECTION_NO_TELEPORT = BUILDER.comment("Внутрь каких построек нельзя эндер-жемчугом и хорусом").defineListAllowEmpty("noTeleportInto",
                java.util.List.of("lab"), () -> "", o -> o instanceof String);
        PROTECTION_SPORE_NAMESPACES = BUILDER.comment("Сущности этих модов (пространства имён) не меняют блоки в коробках построек: рост Spore,",
                        "курганы, снаряды, «гриферы». Пустой список — проверка выключена. Задача 17: курган Spore Inquisition разросся по отсеку")
                .defineListAllowEmpty("sporeGuardNamespaces", java.util.List.of("spore", "inqui"), () -> "", o -> o instanceof String);
        PROTECTION_GUARD_TYPES = BUILDER.comment("Сущности (id типа), которые не меняют блоки в коробках построек и в зоне щита. Драконы, циклопы, тролли",
                        "Ice and Fire меняют блоки напрямую, без событий NeoForge (задача 22, п. 5). Яйца драконов не вписывать:",
                        "ледяное яйцо вылупляется через блок льда")
                .defineListAllowEmpty("blockGuardTypes", IAF_GRIEFERS, () -> "", o -> o instanceof String);
        SPORE_OPEN_STAGE = BUILDER.comment("С какой стадии сервера в мир допускаются сущности Spore (те же пространства имён, что sporeGuardNamespaces).",
                        "Раньше — ни мобов, ни курганов, ни сущностей роста (тест 4: «Spore закрыта до Понимания»). 1 — без замка")
                .defineInRange("sporeOpenStage", 4, 1, 5);
        SKIES_RAID_STAGE = BUILDER.comment("С какой стадии сервера Hostile Skies сам присылает рейды воздушных кораблей (тест 28: «крейсер со стадией»;",
                        "заметки 05 и 11: корабли — 3-й этап). Раньше автоматических рейдов нет; команда мода для оператора работает всегда. 1 — без замка")
                .defineInRange("hostileSkiesRaidStage", 3, 1, 5);
        BUILDER.pop();
    }

    // --- knowledge: знания и стадии сервера (заметка «07 Книга знаний», тесты 11–13) ---
    /** Неизвестные предметы в JEI: подпись «???» или нет в списке совсем. */
    public enum RecipeViewer { QUESTION_MARKS, HIDDEN }

    public static final ModConfigSpec.BooleanValue CAT_CHATTER_ENABLED;
    public static final ModConfigSpec.DoubleValue CAT_CHATTER_RANGE;
    public static final ModConfigSpec.DoubleValue CAT_CHATTER_HEAR_RANGE;
    public static final ModConfigSpec.IntValue CAT_CHATTER_COOLDOWN;
    public static final ModConfigSpec.IntValue CAT_CHATTER_REPLY_TICKS;
    public static final ModConfigSpec.BooleanValue CAT_REACTIONS_ENABLED;
    public static final ModConfigSpec.IntValue CAT_REACTION_CHECK_TICKS;
    public static final ModConfigSpec.IntValue CAT_REACTION_COOLDOWN;
    public static final ModConfigSpec.DoubleValue CAT_REACTION_RADIUS;
    public static final ModConfigSpec.DoubleValue CAT_LEARN_CHANCE;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> CAT_INFECTION_EFFECTS;
    public static final ModConfigSpec.BooleanValue CAT_LOOT_STAGES;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> CAT_LOOT_REPLACEMENTS;
    public static boolean catLootByStage() { return b(CAT_LOOT_STAGES); }
    public static java.util.List<? extends String> catLootReplacements() { return c(CAT_LOOT_REPLACEMENTS); }

    static {
        BUILDER.comment("Личные коты (мод «Кот-компаньон»): реплики о котах других игроков. Без мода раздел не работает").push("companion");
        CAT_LOOT_STAGES = BUILDER.comment("Задача 22: добыча кота (шахта, лес, урожай, клад) проверяется стадией сервера — закрытую руду он не",
                "ищет, а сломав по приказу, получает то же, что маска; закрытые предметы меняются на доступные").define("lootByStage", true);
        CAT_LOOT_REPLACEMENTS = BUILDER.comment("Чем заменять закрытое: «стадия=предмет|предмет» — строка самой высокой стадии ≤ стадии сервера,",
                "предмет — случайный из неё (сами замены тоже проверяются стадией; ничего не подошло — булыжник)")
                .defineListAllowEmpty("lootReplacements", List.of("1=minecraft:cobblestone|minecraft:coal|minecraft:raw_copper|minecraft:flint",
                        "2=minecraft:cobblestone|minecraft:coal|minecraft:raw_iron|minecraft:raw_copper",
                        "3=minecraft:coal|minecraft:raw_iron|minecraft:raw_gold|minecraft:redstone",
                        "4=minecraft:raw_iron|minecraft:raw_gold|minecraft:redstone|minecraft:lapis_lazuli|minecraft:diamond"),
                        () -> "1=minecraft:cobblestone", o -> o instanceof String);
        CAT_CHATTER_ENABLED = BUILDER
                .comment("Коты разных игроков при встрече говорят друг о друге")
                .define("chatter", true);
        CAT_CHATTER_RANGE = BUILDER
                .comment("С какого расстояния коты замечают друг друга, блоки")
                .defineInRange("range", 10.0, 2.0, 32.0);
        CAT_CHATTER_HEAR_RANGE = BUILDER
                .comment("Игроки в таком радиусе видят реплику в чате, блоки")
                .defineInRange("hearRange", 24.0, 4.0, 64.0);
        CAT_CHATTER_COOLDOWN = BUILDER
                .comment("Пауза между разговорами одной пары котов, секунды")
                .defineInRange("cooldownSeconds", 300, 10, 86400);
        CAT_CHATTER_REPLY_TICKS = BUILDER
                .comment("Через сколько тиков отвечает второй кот")
                .defineInRange("replyTicks", 60, 1, 600);
        CAT_REACTIONS_ENABLED = BUILDER
                .comment("Свой кот реагирует на стадии, знания, Живу, ОРИОН, заражение и ивенты (нужен форк кота сборки с BoryaApi)")
                .define("reactions", true);
        CAT_REACTION_CHECK_TICKS = BUILDER
                .comment("Как часто сравнивать состояние игрока для реакций кота, тики")
                .defineInRange("reactionCheckTicks", 20, 5, 1200);
        CAT_REACTION_COOLDOWN = BUILDER
                .comment("Пауза между обычными реакциями кота одного игрока, секунды (стадия, Жива и ивенты — без паузы)")
                .defineInRange("reactionCooldownSeconds", 45, 0, 86400);
        CAT_REACTION_RADIUS = BUILDER
                .comment("В каком радиусе кот замечает машины ОРИОНа, заражённых и мобов Spore, блоки")
                .defineInRange("reactionRadius", 24.0, 4.0, 96.0);
        CAT_LEARN_CHANCE = BUILDER
                .comment("Вероятность, что кот скажет что-то об изученном знании (0..1)")
                .defineInRange("learnChance", 0.25, 0.0, 1.0);
        CAT_INFECTION_EFFECTS = BUILDER
                .comment("Эффекты заражения игрока: id эффекта или «пространство:*»")
                .defineListAllowEmpty("infectionEffects", java.util.List.of("spore:*"), () -> "spore:*", o -> o instanceof String);
        BUILDER.pop();
    }

    public static final ModConfigSpec.BooleanValue KNOWLEDGE_ENABLED;
    public static final ModConfigSpec.BooleanValue KNOWLEDGE_CREATIVE_BYPASS;
    public static final ModConfigSpec.IntValue KNOWLEDGE_DEFAULT_STAGE;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> KNOWLEDGE_ITEM_STAGES;
    public static final ModConfigSpec.EnumValue<RecipeViewer> KNOWLEDGE_RECIPE_VIEWER;
    public static final ModConfigSpec.IntValue KNOWLEDGE_ORION_VIEWER_STAGE;
    public static final ModConfigSpec.IntValue KNOWLEDGE_LOOK_TICKS;
    public static final ModConfigSpec.IntValue KNOWLEDGE_LOOK_INTERVAL;
    public static final ModConfigSpec.DoubleValue KNOWLEDGE_LOOK_BLOCK_RANGE;
    public static final ModConfigSpec.DoubleValue KNOWLEDGE_LOOK_ENTITY_RANGE;
    public static final ModConfigSpec.IntValue KNOWLEDGE_INVENTORY_INTERVAL;
    public static final ModConfigSpec.BooleanValue KNOWLEDGE_CRYSTAL_CONSUMED;
    public static final ModConfigSpec.IntValue KNOWLEDGE_COMMAND_PERMISSION;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> KNOWLEDGE_RESULT_SLOTS;
    public static final ModConfigSpec.IntValue KNOWLEDGE_NOTE_LENGTH, KNOWLEDGE_CHAIN_DELAY, KNOWLEDGE_FEAT_CHECK, KNOWLEDGE_FEAT_SLOW, KNOWLEDGE_FEAT_NEAR, KNOWLEDGE_FEAT_GUNNER;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends Integer>> KNOWLEDGE_TRIAL_PERCENT;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends Integer>> KNOWLEDGE_AUTO_ADVANCE;
    public static final ModConfigSpec.BooleanValue KNOWLEDGE_RECIPE_STAGES;
    private static final ModConfigSpec.BooleanValue DESIGN_A_ONCE, DESIGN_B_ONCE, GIFTS_ONCE, BALANCE_C_ONCE, PART_B_ONCE, STORY_C_ONCE, LAUNCH_ONCE, NUKE_LAST_ONCE;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> KNOWLEDGE_NATURAL_ITEMS;
    public static final ModConfigSpec.IntValue KNOWLEDGE_RECIPE_STAGE_ITERATIONS;
    public static final ModConfigSpec.BooleanValue KNOWLEDGE_INGREDIENT_CHECK;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> KNOWLEDGE_ORE_MASKS;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> KNOWLEDGE_DIMENSION_STAGES;

    static {
        BUILDER.comment("Знания игроков: файлы — data/vivacore/knowledge, инструкция — docs/knowledge.md").push("knowledge");
        KNOWLEDGE_ENABLED = BUILDER
                .comment("Включить запреты и изучение. false — всё доступно всем, изученное не теряется")
                .define("enabled", true);
        KNOWLEDGE_CREATIVE_BYPASS = BUILDER
                .comment("Творческий режим не проверяет знания")
                .define("creativeBypass", true);
        KNOWLEDGE_DEFAULT_STAGE = BUILDER
                .comment("Стадия предметов, которых нет ни в одном знании и ни в одной строке itemStages (1 = открыты сразу)")
                .defineInRange("defaultStage", 1, 1, 5);
        KNOWLEDGE_ITEM_STAGES = BUILDER
                .comment("Стадия предметов и блоков без знания. Строка «что=стадия»:",
                        "  minecraft:blaze_rod=ponimanie — один предмет; create=samosoznanie — весь мод; create*=samosoznanie — все моды с таким началом id.",
                        "Побеждает самое точное. Стадия: rozhdenie, pervye_shagi, samosoznanie, ponimanie, ozarenie или число 1–5.",
                        "Предмет, который есть в знании, проверяется только по знанию — строки отсюда на него не действуют.")
                .defineListAllowEmpty("itemStages", java.util.stream.Stream.concat(java.util.stream.Stream.of(
                        // стадия 1: открыто сразу, хоть префикс и общий (aero* — стадия 4); природные блоки, которым камнерез модов дал рецепт
                        "aeroclaims=rozhdenie", "minecraft:calcite=rozhdenie", "minecraft:basalt=rozhdenie",
                        "minecraft:smooth_basalt=rozhdenie",
                        // стадия 2 — железо, алмазы и простые моды (решение 15.12)
                        "minecraft:iron_ingot=pervye_shagi", "minecraft:raw_iron=pervye_shagi", "minecraft:iron_nugget=pervye_shagi",
                        "minecraft:iron_block=pervye_shagi", "minecraft:raw_iron_block=pervye_shagi", "minecraft:iron_ore=pervye_shagi",
                        "minecraft:deepslate_iron_ore=pervye_shagi", "minecraft:diamond=pervye_shagi",
                        "minecraft:diamond_block=pervye_shagi", "minecraft:diamond_ore=pervye_shagi",
                        "minecraft:deepslate_diamond_ore=pervye_shagi", "minecraft:mace=pervye_shagi", "minecraft:heavy_core=pervye_shagi",
                        "farmersdelight=pervye_shagi", "rusticdelight=pervye_shagi", "supplementaries=pervye_shagi",
                        "suppsquared=pervye_shagi", "amendments=pervye_shagi", "handcrafted=pervye_shagi", "comforts=pervye_shagi",
                        "chipped=pervye_shagi", "chisel_chipped_integration=pervye_shagi", "connectedglass=pervye_shagi",
                        "simplylight=pervye_shagi", "sophisticatedbackpacks=pervye_shagi", "sophisticatedstorage=pervye_shagi",
                        "sophisticatedcore=pervye_shagi", "constructionwand=pervye_shagi", "explorerscompass=pervye_shagi",
                        "naturescompass=pervye_shagi", "tinyredstone=pervye_shagi",
                        "simplest_paxels=pervye_shagi", "trashcans=pervye_shagi", "immersive_paintings=pervye_shagi",
                        "dummmmmmy=pervye_shagi", "simple_trowel=pervye_shagi", "measurements=pervye_shagi",
                        // стадия 2 — моды уюта Батыра 17.12 (задача 22); DragN's Livestock без строки — его звери вместо ванильных
                        "vinery=pervye_shagi", "herbalbrews=pervye_shagi", "pantry=pervye_shagi", "mcwholidays=pervye_shagi",
                        "fairylights=pervye_shagi", "snowyspirit=pervye_shagi", "winteroverhaul=pervye_shagi", "jackpot=pervye_shagi",
                        // стадия 2 — новые моды задачи 19 (боссы, Незер, звери, медь); Край Alex's Mobs и Alex's Caves — 3
                        "block_factorys_bosses=pervye_shagi", "luminous_nether=pervye_shagi", "alexsmobs=pervye_shagi",
                        "copperoverthrow=pervye_shagi", "glyphcast=pervye_shagi", "alexsmobs:void_worm_beak=samosoznanie",
                        "alexsmobs:void_worm_eye=samosoznanie", "alexsmobs:void_worm_mandible=samosoznanie",
                        "alexsmobs:void_worm_effigy=samosoznanie", "alexsmobs:dimensional_carver=samosoznanie",
                        "alexsmobs:shattered_dimensional_carver=samosoznanie", "alexsmobs:mysterious_worm=samosoznanie",
                        "alexsmobs:spectre_sail=samosoznanie", "alexsmobs:enderiophage_rocket=samosoznanie",
                        "alexsmobs:ender_residue=samosoznanie", "alexsmobs:cosmic_cod=samosoznanie",
                        "alexsmobs:cosmic_cod_bucket=samosoznanie", "alexsmobs:endolocator=samosoznanie",
                        "alexsmobs:chorus_on_a_stick=samosoznanie", "alexsmobs:end_pirate_anchor=samosoznanie",
                        "alexsmobs:end_pirate_anchor_winch=samosoznanie", "alexsmobs:end_pirate_door=samosoznanie",
                        "alexsmobs:end_pirate_flag=samosoznanie", "alexsmobs:end_pirate_ship_wheel=samosoznanie",
                        "alexsmobs:end_pirate_trapdoor=samosoznanie", "alexscaves=samosoznanie",
                        // стадия 3 — Create и его дополнения
                        "create*=samosoznanie", "copycats=samosoznanie", "bits_n_bobs=samosoznanie", "bits_n_tracks=samosoznanie",
                        "bellsandwhistles=samosoznanie", "dndecor=samosoznanie", "dndesires=samosoznanie", "gnkinetics=samosoznanie",
                        "sliceanddice=samosoznanie", "escalated=samosoznanie", "mechanical_botany=samosoznanie",
                        "rubberworks=samosoznanie", "irons_artifice=samosoznanie", "creatorsword=samosoznanie",
                        "extra_gauges=samosoznanie", "azimuth=samosoznanie", "deployer=samosoznanie", "copycatplusadditions=samosoznanie",
                        // стадия 4 — латунь и всё после
                        "create:brass_ingot=ponimanie", "create:brass_nugget=ponimanie", "create:brass_sheet=ponimanie",
                        "create:brass_block=ponimanie", "create:brass_casing=ponimanie", "create:brass_hand=ponimanie",
                        "create:electron_tube=ponimanie", "create:precision_mechanism=ponimanie", "create:mechanical_arm=ponimanie",
                        "create:mechanical_crafter=ponimanie", "create:deployer=ponimanie", "create:blaze_burner=ponimanie",
                        "create:empty_blaze_burner=ponimanie", "create:blaze_cake=ponimanie", "create:blaze_cake_base=ponimanie",
                        "create:steam_engine=ponimanie", "create_aeronautics*=ponimanie", "aeronautics*=ponimanie", "simulated*=ponimanie",
                        "aero*=ponimanie", "immersive_aircraft=ponimanie", "create_new_age=ponimanie", "createdieselgenerators=ponimanie",
                        "petrochem=ponimanie", "powergrid=ponimanie", "electroenergetics=ponimanie", "createaddition=ponimanie",
                        "createpropulsion=ponimanie", "create_submarine=ponimanie", "create_abyss=ponimanie", "create_high_seas=ponimanie",
                        "createornithopterglider=ponimanie", "createrailwaysnavigator=ponimanie", "create_train_parts=ponimanie",
                        "drivebywire*=ponimanie", "cgs=ponimanie", "railways=ponimanie", "numismatics=ponimanie", "numismatics:creative_vendor=rozhdenie",
                        "numismatics:spur=rozhdenie", "numismatics:bevel=rozhdenie", "numismatics:sprocket=rozhdenie", "numismatics:cog=rozhdenie", "numismatics:crown=rozhdenie", "numismatics:sun=rozhdenie",
                        "computercraft=ponimanie", "ccsconnector=ponimanie", "simpleradio=ponimanie", "createbigcannons=ponimanie", "ntgl=ponimanie",
                        "cbc_at=ponimanie", "cbcatfix=ponimanie", "cbc_cryo_cannon=ponimanie", "chromeware=ponimanie", "spore=ponimanie",
                        "sporeinquisition=ponimanie", "sophisticatedairtank=ponimanie", "coastersengineered=ponimanie", "tracks=ponimanie",
                        "offroad=ponimanie", "offroadstepup=ponimanie", "create_lnl=ponimanie", "hotstuff=ponimanie",
                        "compactflap=ponimanie", "dashpanels=ponimanie", "drivebysable=ponimanie", "vsfluidlink=ponimanie",
                        "sable_schematic_api=ponimanie", "synaxis=ponimanie", "let_it_walk=ponimanie", "sinfyukesmod=ponimanie",
                        "cmpackagepipebomb=ponimanie", "cmparallelpipes=ponimanie", "hostile_skies=ponimanie",
                        "linearbearing=ponimanie", "kineticgrip=ponimanie", "buildinggadgets2=ponimanie",
                        "create_mob_spawners=ponimanie", "create_sa=ponimanie", "create_radar=ponimanie",
                        "create_flight_control=ponimanie", "createthrusters=ponimanie", "create_hypertube=ponimanie",
                        "create_mobile_packages=ponimanie", "create_tweaked_controllers=ponimanie", "createtransmission=ponimanie",
                        "create_pattern_schematics=ponimanie", "createshufflefilter=ponimanie", "sim_copycats=ponimanie", "tentaworks=ponimanie",
                        // стадия 4 — токсичные пещеры Alex's Caves (задача 19)
                        "alexscaves:radrock=ponimanie", "alexscaves:radrock_slab=ponimanie",
                        "alexscaves:radrock_stairs=ponimanie", "alexscaves:radrock_wall=ponimanie",
                        "alexscaves:radrock_bricks=ponimanie", "alexscaves:radrock_brick_slab=ponimanie",
                        "alexscaves:radrock_brick_stairs=ponimanie", "alexscaves:radrock_brick_wall=ponimanie",
                        "alexscaves:radrock_chiseled=ponimanie", "alexscaves:radrock_uranium_ore=ponimanie",
                        "alexscaves:acidic_radrock=ponimanie", "alexscaves:uranium=ponimanie",
                        "alexscaves:uranium_shard=ponimanie", "alexscaves:uranium_rod=ponimanie",
                        "alexscaves:block_of_uranium=ponimanie", "alexscaves:acid_bucket=ponimanie",
                        "alexscaves:hazmat_mask=ponimanie", "alexscaves:hazmat_chestplate=ponimanie",
                        "alexscaves:hazmat_leggings=ponimanie", "alexscaves:hazmat_boots=ponimanie",
                        "alexscaves:hazmat_block=ponimanie", "alexscaves:hazmat_warning_block=ponimanie",
                        "alexscaves:hazmat_skull_block=ponimanie", "alexscaves:nuclear_bomb=ponimanie",
                        "alexscaves:nuclear_furnace=ponimanie", "alexscaves:nuclear_furnace_component=ponimanie",
                        "alexscaves:nuclear_siren=ponimanie", "alexscaves:fissile_core=ponimanie",
                        "alexscaves:radon_bottle=ponimanie", "alexscaves:radgill=ponimanie",
                        "alexscaves:radgill_bucket=ponimanie", "alexscaves:cooked_radgill=ponimanie",
                        "alexscaves:toxic_paste=ponimanie", "alexscaves:unrefined_waste=ponimanie",
                        "alexscaves:waste_drum=ponimanie", "alexscaves:green_soylent=ponimanie",
                        "alexscaves:remote_detonator=ponimanie", "alexscaves:raygun=ponimanie",
                        "alexscaves:tremorzilla_egg=ponimanie", "alexscaves:sulfur=ponimanie",
                        "alexscaves:sulfur_bud_small=ponimanie", "alexscaves:sulfur_bud_medium=ponimanie",
                        "alexscaves:sulfur_bud_large=ponimanie", "alexscaves:sulfur_cluster=ponimanie",
                        "alexscaves:spelunkie=ponimanie",
                        // стадия 5 — атом
                        "createnuclear=ozarenie"), MODS_22_5_STAGES.stream()).toList(),
                        () -> "minecraft:stick=rozhdenie", o -> o instanceof String);
        KNOWLEDGE_NATURAL_ITEMS = BUILDER
                .comment("Природные предметы, которых нет в таблицах добычи (задача 18): их даёт код моба, рамка в постройке,",
                        "модификатор добычи или ведро. Стадия по рецепту их не поднимает, аудит считает их добываемыми с их стадии")
                .defineListAllowEmpty("naturalItems", java.util.stream.Stream.concat(java.util.stream.Stream.of("minecraft:nether_star",
                        "minecraft:dragon_egg", "minecraft:dragon_head", "minecraft:dragon_breath", "minecraft:elytra",
                        "minecraft:powder_snow_bucket", "farmersdelight:straw", "rusticdelight:calamari"),
                        java.util.stream.Stream.concat(JACKPOT_VINERY_NATURAL.stream(), MODS_22_5_NATURAL.stream())).toList(),
                        () -> "minecraft:nether_star", o -> o instanceof String);
        KNOWLEDGE_RECIPE_STAGES = BUILDER
                .comment("Стадия по рецепту (задача 18): предмет без знания и без строки «id=стадия» не раньше самой поздней стадии",
                        "ингредиентов своего самого раннего рецепта (рекурсивно). Строка мода — нижняя граница. Проверка: /viva admin knowledge dump")
                .define("recipeStages", true);
        KNOWLEDGE_RECIPE_STAGE_ITERATIONS = BUILDER
                .comment("Стадия по рецепту: сколько проходов по рецептам самое большее (длина самой длинной цепочки крафта)")
                .defineInRange("recipeStageIterations", 64, 1, 1000);
        KNOWLEDGE_INGREDIENT_CHECK = BUILDER
                .comment("Крафт в сетке (верстак, 2×2, кузнечный стол, камнерез, наковальня, сетки модов на ResultContainer) не отдаёт",
                        "результат, если в сетке лежит предмет, которым игрок не может пользоваться (задача 18)")
                .define("ingredientCheck", true);
        KNOWLEDGE_ORE_MASKS = BUILDER
                .comment("Руда под маскировкой (задача 18): «руда=маска=стадия». До стадии руда выглядит как маска и игроку даёт то же,",
                        "что маска (AStages, тест 13). Бур и взрыв достают настоящую руду. Строки руд модов, которых нет, пропускаются")
                .defineListAllowEmpty("oreMasks", java.util.stream.Stream.concat(java.util.stream.Stream.of(
                        "minecraft:iron_ore=minecraft:stone=pervye_shagi", "minecraft:deepslate_iron_ore=minecraft:deepslate=pervye_shagi",
                        "minecraft:raw_iron_block=minecraft:stone=pervye_shagi",
                        "minecraft:diamond_ore=minecraft:stone=pervye_shagi", "minecraft:deepslate_diamond_ore=minecraft:deepslate=pervye_shagi",
                        "create:zinc_ore=minecraft:stone=samosoznanie", "create:deepslate_zinc_ore=minecraft:deepslate=samosoznanie",
                        // Create Nuclear — стадия 5 (знания uranium, lead_metal, thorium, nitrate)
                        "createnuclear:uranium_ore=minecraft:stone=ozarenie", "createnuclear:deepslate_uranium_ore=minecraft:deepslate=ozarenie",
                        "createnuclear:lead_ore=minecraft:stone=ozarenie", "createnuclear:deepslate_lead_ore=minecraft:deepslate=ozarenie",
                        "createnuclear:thorium_ore=minecraft:stone=ozarenie", "createnuclear:deepslate_thorium_ore=minecraft:deepslate=ozarenie",
                        "createnuclear:nitrate_ore=minecraft:stone=ozarenie", "createnuclear:deepslate_nitrate_ore=minecraft:deepslate=ozarenie",
                        "createpropulsion:platinum_ore=minecraft:stone=ponimanie",
                        "createpropulsion:deepslate_platinum_ore=minecraft:deepslate=ponimanie"), MODS_22_5_ORE_MASKS.stream()).toList(),
                        () -> "minecraft:iron_ore=minecraft:stone=pervye_shagi", o -> o instanceof String);
        KNOWLEDGE_DIMENSION_STAGES = BUILDER
                .comment("Измерения по стадии сервера (задача 18): «измерение=стадия». Игрок не пройдёт в измерение раньше стадии —",
                        "иначе в Незер можно попасть на стадии 1 огненным зарядом из сундука руин портала")
                .defineListAllowEmpty("dimensionStages", java.util.stream.Stream.concat(java.util.stream.Stream.of("minecraft:the_nether=pervye_shagi",
                        "minecraft:the_end=samosoznanie"), MODS_22_5_DIMENSIONS.stream()).toList(),
                        () -> "minecraft:the_nether=pervye_shagi", o -> o instanceof String);
        KNOWLEDGE_RECIPE_VIEWER = BUILDER
                .comment("Неизвестные предметы в JEI: QUESTION_MARKS — видны с подписью «???», HIDDEN — нет в списке, пока не изучены")
                .defineEnum("recipeViewer", RecipeViewer.QUESTION_MARKS);
        KNOWLEDGE_ORION_VIEWER_STAGE = BUILDER
                .comment("С какой стадии сервера в JEI видны детали машин ОРИОНа, латунный ключ и устройство имплантирования. Раньше их имена —",
                        "подсказка о будущем. Яйца машин и стены лаборатории в выживании не видны никогда, в творческом видно всё")
                .defineInRange("orionViewerStage", 3, 1, 5);
        KNOWLEDGE_LOOK_TICKS = BUILDER
                .comment("Сколько тиков без перерыва смотреть, чтобы изучить (30 = 1,5 секунды)")
                .defineInRange("lookTicks", 30, 1, 1200);
        KNOWLEDGE_LOOK_INTERVAL = BUILDER
                .comment("Как часто (в тиках) проверять, куда смотрит игрок")
                .defineInRange("lookCheckTicks", 5, 1, 100);
        KNOWLEDGE_LOOK_BLOCK_RANGE = BUILDER
                .comment("С какого расстояния (в блоках) изучается блок")
                .defineInRange("lookBlockRange", 8.0, 1.0, 64.0);
        KNOWLEDGE_LOOK_ENTITY_RANGE = BUILDER
                .comment("С какого расстояния (в блоках) изучается моб или предмет в руках другого игрока")
                .defineInRange("lookEntityRange", 16.0, 1.0, 64.0);
        KNOWLEDGE_INVENTORY_INTERVAL = BUILDER
                .comment("Как часто (в тиках) проверять инвентарь: находки и ингредиенты, взятые не с земли (сундук, другой игрок)")
                .defineInRange("inventoryCheckTicks", 20, 1, 1200);
        KNOWLEDGE_CRYSTAL_CONSUMED = BUILDER
                .comment("«Кристалл памяти» расходуется при изучении; false — остаётся пустым")
                .define("crystalConsumed", true);
        KNOWLEDGE_COMMAND_PERMISSION = BUILDER
                .comment("Уровень прав для /viva admin knowledge status, list, grant, revoke, page")
                .defineInRange("commandPermissionLevel", 2, 0, 4);
        KNOWLEDGE_RESULT_SLOTS = BUILDER
                .comment("Слоты готового продукта в меню модов: неизвестный предмет из них не забрать. Полное имя класса слота;",
                        "верстак, печь, коптильня, плавильня, камнерез, кузнечный стол и наковальня закрыты всегда")
                .defineListAllowEmpty("resultSlots", java.util.List.of(
                        "vectorwing.farmersdelight.common.block.entity.container.CookingPotResultSlot"),
                        () -> "mod.package.ResultSlot", o -> o instanceof String);
        KNOWLEDGE_NOTE_LENGTH = BUILDER
                .comment("Планшет: длина личной заметки к знанию, символов")
                .defineInRange("noteLength", 30, 1, 100);
        KNOWLEDGE_CHAIN_DELAY = BUILDER
                .comment("Цепочки (requires в файле знания): знание, которое ждало другие, приходит само — по одному и не раньше чем через",
                        "столько секунд после предыдущего умения. 0 — сразу")
                .defineInRange("chainDelaySeconds", 30, 0, 3600);
        KNOWLEDGE_FEAT_CHECK = BUILDER
                .comment("Подвиги: раз во сколько секунд сверять статистику, заказы, измерение, на ком сидит игрок")
                .defineInRange("featCheckSeconds", 1, 1, 600);
        KNOWLEDGE_FEAT_SLOW = BUILDER
                .comment("Подвиги: раз во сколько секунд сверять биом и импланты (кратно featCheckSeconds)")
                .defineInRange("featSlowSeconds", 10, 1, 600);
        KNOWLEDGE_FEAT_NEAR = BUILDER
                .comment("Подвиги: в скольких блоках от места ивента победа засчитывается игроку (налёт мародёров)")
                .defineInRange("featNearRadius", 128, 16, 1024);
        KNOWLEDGE_FEAT_GUNNER = BUILDER
                .comment("Подвиги: в скольких блоках от большой пушки искать стрелка (ближайший игрок; хозяина у снаряда нет)")
                .defineInRange("featGunnerRadius", 32, 4, 256);
        KNOWLEDGE_TRIAL_PERCENT = BUILDER
                .comment("Испытание стадии (Батыр 15.12, 20:37): открыто, когда серверу (хотя бы одному игроку) известно не меньше",
                        "этой доли умений стадии, %; встречи (существа) и подвиги не считаются. Нужное число округляется вниз, но не меньше 1.",
                        "По порядку — стадии 1…5; нет числа для стадии — берётся последнее.",
                        "Часть Б (22.12): 17 из 22, 33 из 52, 31 из 48, 46 из 77, 12 из 20 — docs/knowledge/part-b.md, раздел 2")
                .defineList("trialPercent", java.util.List.of(80, 65, 65, 60, 60), () -> 60,
                        o -> o instanceof Integer n && n >= 1 && n <= 100);
        DESIGN_A_ONCE = BUILDER
                .comment("Служебное: конфиг уже перенесён под знания Г1, часть А (20.12). Не менять")
                .define("designAOnce", false);
        DESIGN_B_ONCE = BUILDER
                .comment("Служебное: конфиг уже перенесён под знания Г2 и баланс 21.12. Не менять")
                .define("designBOnce", false);
        GIFTS_ONCE = BUILDER
                .comment("Служебное: заказы-подарки (gift_*) уже дописаны в orders.pool. Не менять")
                .define("giftsOnce", false);
        BALANCE_C_ONCE = BUILDER
                .comment("Служебное: конфиг уже перенесён под баланс 22.12 (стержни Всполоха в проекте, пороги репутации). Не менять")
                .define("balanceCOnce", false);
        STORY_C_ONCE = BUILDER
                .comment("Служебное: пороги событий стадии 4 уже снижены под цепочки знаний (22.12). Не менять")
                .define("storyChainsOnce", false);
        LAUNCH_ONCE = BUILDER
                .comment("Служебное: заказы стадий 2–5 и детали машин в лавке (23.12) уже дописаны. Не менять")
                .define("launchOnce", false);
        NUKE_LAST_ONCE = BUILDER
                .comment("Служебное: ядерный удар уже убран из событий по порогам (30.12). Не менять")
                .define("nukeLastOnce", false);
        PART_B_ONCE = BUILDER
                .comment("Служебное: конфиг уже перенесён под виды знаний (часть Б, 22.12): доли испытания и пороги событий — от умений. Не менять")
                .define("partBOnce", false);
        KNOWLEDGE_AUTO_ADVANCE = BUILDER
                .comment("Стадии, которые открывают следующую сами, без команды, как только пройден порог trialPercent",
                        "(Батыр 16.12: стадия 1; с 20.12 порог 80 %). У остальных стадий своё испытание")
                .defineList("autoAdvanceStages", java.util.List.of(1), () -> 1,
                        o -> o instanceof Integer n && n >= 1 && n <= 4);
        BUILDER.pop();
    }

    // --- events (задача 14) ---
    public static final ModConfigSpec.IntValue EVENTS_COMMAND_PERMISSION, EVENTS_BAR_INTERVAL;
    public static final ModConfigSpec.BooleanValue EVENTS_PAUSE_WHEN_EMPTY, EVENTS_SLEEP_COUNTS;
    public static final ModConfigSpec.IntValue ZOMBIE_DAYS;
    public static final ModConfigSpec.EnumValue<dev.rezus.vivacore.events.ZombieEvent.After> ZOMBIE_AFTER;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> ZOMBIE_KEEP;
    public static final ModConfigSpec.IntValue RAID_DAYS, RAID_LEVEL, RAID_BASE_WAVES;
    public static final ModConfigSpec.IntValue BOSS_DAYS;
    public static final ModConfigSpec.DoubleValue BOSS_MIN_DISTANCE, BOSS_MAX_DISTANCE, BOSS_HOME_DISTANCE;
    public static final ModConfigSpec.EnumValue<dev.rezus.vivacore.events.BossHuntEvent.Announce> BOSS_ANNOUNCE;
    public static final ModConfigSpec.DoubleValue BOSS_NOTICE;
    public static final ModConfigSpec.BooleanValue BOSS_GLOWING;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> BOSS_TYPES;
    public static final ModConfigSpec.DoubleValue BLOODMOON_HEALTH, BLOODMOON_DAMAGE, BLOODMOON_SPEED, BLOODMOON_NOTICE;
    public static final ModConfigSpec.IntValue SPRING_DAYS, SPRING_RADIUS, SPRING_GROWTH_TRIES;

    private static final ModConfigSpec.IntValue eventVillageMargin;
    /** Объявлены до блока настроек — он их читает. Пороги — доля умений, часть Б (tools/knowledge/story.py, docs/knowledge/part-b.md, раздел 2); OLD — задачи 23, для переноса. */
    /** Джауза приходит и после первого раза: иначе после отмены ОРИОНа ядро для «Апогея» почти негде взять (23.12). */
    private static final String TITAN_AGAIN = "4|55|boss:mech_titan|boss:mech_titan";
    private static final List<String> STORY_TABLE_DEFAULT = List.of("1|50|fullmoon|fullmoon", "2|50|zombie|zombie,bloodmoon,spring", "2|63|boss:yeti|boss*2",
            "3|20|boss:sandworm|", "3|35|boss:underworld_knight|", "3|50|boss:infernal_dragon|", "3|58|meteor|meteor,weather:rain", "3|64|marauders|marauders",
            "4|28|noticed|noticed", "4|44|outbreak|outbreak,weather:snow", "4|50|army|", TITAN_AGAIN);
    /** Пороги части Б до проверки геймдизайнера (22.12): стадия 4 без поправки на цепочки. */
    private static final List<String> STORY_TABLE_C = List.of("1|50|fullmoon|fullmoon", "2|50|zombie|zombie,bloodmoon", "2|63|boss:yeti|boss",
            "3|58|meteor|meteor,weather:rain", "3|64|marauders|marauders", "4|41|noticed|noticed", "4|51|outbreak|outbreak,weather:snow",
            "4|57|army|", "5|0|nuke|nuke*0.2");
    /** Пороги с 21.12 по 22.12: доля всех знаний, а не умений. */
    private static final List<String> STORY_TABLE_B = List.of("1|50|fullmoon|fullmoon", "2|37|zombie|zombie,bloodmoon", "2|48|boss:yeti|boss",
            "3|50|meteor|meteor,weather:rain", "3|60|marauders|marauders", "4|40|noticed|noticed", "4|49|outbreak|outbreak,weather:snow",
            "4|57|army|", "5|0|nuke|nuke*0.2");
    /** Пороги стадии 4 с 20.12 по 21.12, до данных Г2. */
    private static final List<String> STORY_TABLE_A = List.of("1|50|fullmoon|fullmoon", "2|37|zombie|zombie,bloodmoon", "2|48|boss:yeti|boss",
            "3|50|meteor|meteor,weather:rain", "3|60|marauders|marauders", "4|58|noticed|noticed", "4|62|outbreak|outbreak,weather:snow",
            "4|68|army|", "5|0|nuke|nuke*0.2");
    private static final List<String> STORY_TABLE_OLD = List.of("1|50|fullmoon|fullmoon", "2|30|zombie|zombie,bloodmoon", "2|70|boss:yeti|boss",
            "3|40|meteor|meteor,weather:rain", "3|80|marauders|marauders", "4|20|noticed|noticed", "4|50|outbreak|outbreak,weather:snow",
            "4|80|army|", "5|0|nuke|nuke*0.2");

    static {
        BUILDER.comment("Ивенты по командам: /viva admin event start | stop | list").push("events");
        EVENT_REWARDS = BUILDER.comment("Награда у старосты утром после события: событие|врагов|шпор|страниц|репутации. Считаются fullmoon, bloodmoon, zombie, outbreak")
                .defineListAllowEmpty("rewards", java.util.List.of("fullmoon|8|10|0|2", "bloodmoon|12|30|1|3", "zombie|40|60|2|5", "outbreak|10|60|1|4"), () -> "",
                        o -> o instanceof String s && s.matches("\\w+(\\|\\s*\\d{1,6}\\s*){4}"));
        EVENTS_COMMAND_PERMISSION = BUILDER.comment("Уровень прав для команд").defineInRange("commandPermission", 2, 0, 4);
        EVENTS_PAUSE_WHEN_EMPTY = BUILDER.comment("Таймеры стоят, пока на сервере нет ни одного игрока").define("pauseWhenEmpty", true);
        EVENTS_SLEEP_COUNTS = BUILDER.comment("Проспали ночь — таймеры идут вместе с солнцем. false — день всегда 20 минут игры").define("sleepCounts", true);
        eventVillageMargin = BUILDER.comment("Рейды, мародёры и ракета не целятся в деревню фелинов и ближе стольких блоков к ней").defineInRange("villageMargin", 48, 0, 1000);
        EVENTS_BAR_INTERVAL = BUILDER.comment("Как часто обновлять плашки ивентов на экране игроков, тики").defineInRange("barInterval", 20, 1, 1200);

        BUILDER.comment("Зомби-апокалипсис").push("zombie");
        ZOMBIE_DAYS = BUILDER.comment("Длительность по умолчанию, игровые дни").defineInRange("days", 5, 1, 365);
        ZOMBIE_AFTER = BUILDER.comment("Зомби ивента после его конца: BURN — горят на солнце, VANISH — исчезают, STAY — остаются и не горят").defineEnum("after", dev.rezus.vivacore.events.ZombieEvent.After.BURN);
        ZOMBIE_KEEP = BUILDER.comment("Кого не заменять: «мод:id», «мод:*», «#тег». Машины ОРИОНа и мобы Spore не заменяются никогда").defineListAllowEmpty("keep",
                java.util.List.of("minecraft:drowned", "#c:bosses"), () -> "minecraft:drowned", o -> o instanceof String);
        BUILDER.pop();

        BUILDER.comment("Рейд разбойников на базу игрока").push("raid");
        RAID_DAYS = BUILDER.comment("Сколько дней рейд ждёт и длится, потом разбойники уходят").defineInRange("days", 2, 1, 365);
        RAID_LEVEL = BUILDER.comment("Уровень по умолчанию (1–5): волны и зачарованное оружие").defineInRange("level", 2, 1, 5);
        RAID_BASE_WAVES = BUILDER.comment("Волн в рейде = это число + уровень (не больше 7); с уровня 2 ваниль добавляет ещё одну").defineInRange("baseWaves", 2, 0, 6);
        BUILDER.pop();

        BUILDER.comment("Охота на босса").push("boss");
        BOSS_DAYS = BUILDER.comment("Сколько дней на охоту по умолчанию").defineInRange("days", 4, 1, 365);
        BOSS_MIN_DISTANCE = BUILDER.comment("Не ближе к спавну, блоки").defineInRange("minDistance", 1500.0, 0.0, 1.0e6);
        BOSS_MAX_DISTANCE = BUILDER.comment("Не дальше от спавна, блоки").defineInRange("maxDistance", 3000.0, 0.0, 1.0e6);
        BOSS_HOME_DISTANCE = BUILDER.comment("Не ближе к одобренным домам (/viva admin home), блоки").defineInRange("homeDistance", 200.0, 0.0, 1.0e5);
        BOSS_NOTICE = BUILDER.comment("Босс события замечает игрока на стольких блоках и без прямой видимости; 0 — только как сам моб").defineInRange("noticeDistance", 64.0, 0.0, 256.0);
        BOSS_ANNOUNCE = BUILDER.comment("Что сообщить всем: COORDS — координаты, DIRECTION — сторона света и примерное расстояние от спавна").defineEnum("announce", dev.rezus.vivacore.events.BossHuntEvent.Announce.COORDS);
        BOSS_GLOWING = BUILDER.comment("Босс светится контуром").define("glowing", true);
        BOSS_TYPES = BUILDER.comment("Типы боссов, по строке на тип: «имя=сущность|множитель здоровья» и, если нужна своя награда, «|таблица лута».",
                "Сущность — любая по id, из любого мода. Награда по умолчанию — vivacore:events/boss. Ваниль не даёт здоровья больше 1024").defineListAllowEmpty("types",
                java.util.stream.Stream.concat(java.util.stream.Stream.of("core_guardian=vivacore:core_guardian|2.5", "ravager=minecraft:ravager|6",
                        "mech_titan=vivacore:mech_titan|1", "gunship=vivacore:gunship|1"), BOSSES_RISE.stream()).toList(),
                        () -> "ravager=minecraft:ravager|6", o -> o instanceof String);
        BUILDER.pop();

        BUILDER.comment("Кровавая луна: во сколько раз сильнее враждебные мобы, появившиеся этой ночью").push("bloodmoon");
        BLOODMOON_HEALTH = BUILDER.comment("Здоровье").defineInRange("health", 1.5, 0.1, 10.0);
        BLOODMOON_DAMAGE = BUILDER.comment("Урон в ближнем бою").defineInRange("damage", 1.5, 0.1, 10.0);
        BLOODMOON_SPEED = BUILDER.comment("Скорость").defineInRange("speed", 1.15, 0.1, 3.0);
        BLOODMOON_NOTICE = BUILDER.comment("С какого расстояния враждебные мобы этой ночью чуют игрока и без прямой видимости, блоков; 0 — как обычно").defineInRange("noticeDistance", 48.0, 0.0, 96.0);
        BUILDER.pop();

        BUILDER.comment("Весна Живы: без обычных враждебных мобов в верхнем мире, посевы растут быстрее").push("spring");
        SPRING_DAYS = BUILDER.comment("Длительность по умолчанию, игровые дни").defineInRange("days", 1, 1, 365);
        SPRING_RADIUS = BUILDER.comment("Радиус быстрого роста вокруг игрока, блоки").defineInRange("radius", 24, 1, 64);
        SPRING_GROWTH_TRIES = BUILDER.comment("Сколько случайных блоков проверить вокруг игрока раз в секунду (1000 — рост примерно втрое быстрее)").defineInRange("growthTries", 1000, 0, 20000);
        BUILDER.pop();
        defineEvents22();
        BUILDER.pop();
    }

    // --- события задачи 22: апокалипсис сильнее, ядерный удар, вспышка заражения, «Фабрика заметила», метеориты,
    // полнолуние, вечная непогода, случайный запуск. Номера в «09 Тесты» нет — EventGameTests22.
    private static ModConfigSpec.IntValue marauderDays, marauderLevel, marauderShipCount, marauderLootRadius, marauderLootStacks, marauderCarryStacks;
    private static ModConfigSpec.ConfigValue<java.util.List<? extends String>> marauderShips;
    private static ModConfigSpec.BooleanValue warheadBreakable;
    private static ModConfigSpec.DoubleValue missileDistance, missileHeight, missileSpeed, interceptRadius;
    private static ModConfigSpec.IntValue interceptHits;
    private static ModConfigSpec.ConfigValue<java.util.List<? extends String>> interceptorTypes;
    private static ModConfigSpec.BooleanValue zombieDoors, nukeRealTime, nukeFire, nukeShieldBlocks, storyOn, defenceOn;
    private static ModConfigSpec.IntValue defenceStart, defenceKills, defenceGroup, defenceInterval, defenceNear, defenceTitan, defenceGunship, defenceNuke, defenceWarn, defenceSoon;
    private static ModConfigSpec.ConfigValue<java.util.List<? extends String>> defenceMachines;
    private static ModConfigSpec.DoubleValue zombieGrowth, nukePower, nukeRadius, nukeShieldHeat, meteorPower, meteorChance,
            moonHealth, moonDamage, moonSpeed, moonExtra, storyChance;
    private static ModConfigSpec.IntValue nukeDays, nukeFallout, outbreakDays, outbreakInterval, outbreakCount, outbreakMin, outbreakMax,
            noticedMinutes, noticedAlarm, meteorDays, meteorInterval, meteorMin, meteorMax, meteorAliens, moonNights, weatherDays,
            weatherLayers, storyWarn, storyGap, storyPlayers;
    private static ModConfigSpec.ConfigValue<String> nukeEffect, weatherSnowMode, newYearFrom, newYearTo, newYearZone;
    private static ModConfigSpec.BooleanValue fixShipAir, fixShipPreload, fixArrows;
    private static ModConfigSpec.BooleanValue newYearAuto;
    private static ModConfigSpec.IntValue newYearSoon;
    private static ModConfigSpec.ConfigValue<java.util.List<? extends String>> nukeProtection, outbreakSpore, outbreakMachines,
            meteorAlienTypes, meteorOres, bossStages, storySmall;
    /** Открыто для тестов. */
    public static ModConfigSpec.ConfigValue<java.util.List<? extends String>> STORY_TABLE;

    private static void defineEvents22() {
        BUILDER.push("zombie_apocalypse");
        zombieDoors = BUILDER.comment("Зомби ивента ломают двери (под щитом — нет: щит запрещает мобам ломать блоки)").define("breakDoors", true);
        zombieGrowth = BUILDER.comment("Волны растут: за каждый прошедший день ивента — столько лишних зомби на каждый заменённый спавн",
                "(0.5 — на 3-й день по 1 лишнему, на 5-й по 2)").defineInRange("extraPerDay", 0.5, 0.0, 10.0);
        BUILDER.pop();

        BUILDER.comment("Стадия сервера для случайного выбора босса: «тип=стадия» (команда оператора ставит любого)").push("boss_stages");
        bossStages = BUILDER.defineListAllowEmpty("stages", List.of("ravager=2", "yeti=2", "sandworm=3", "underworld_knight=3",
                "infernal_dragon=3", "core_guardian=99", "gunship=4", "mech_titan=4"), () -> "ravager=2", o -> o instanceof String);
        BUILDER.pop();

        BUILDER.comment("Ядерный удар ОРИОНа по координатам игрока: отсчёт, взрыв, радиация").push("nuke");
        nukeDays = BUILDER.comment("Отсчёт, игровые дни (realTime = true — реальные сутки)").defineInRange("countdownDays", 3, 1, 30);
        nukeRealTime = BUILDER.comment("Отсчёт в реальном времени: идёт и без игроков, сон его не двигает").define("realTime", false);
        nukePower = BUILDER.comment("Сила взрыва (4 — один блок TNT; 16 — как 16 TNT в одной точке)").defineInRange("power", 16.0, 1.0, 64.0);
        nukeFire = BUILDER.comment("Взрыв поджигает").define("fire", true);
        nukeRadius = BUILDER.comment("Радиус радиационной зоны, блоки").defineInRange("radiationRadius", 640.0, 0.0, 4096.0);
        nukeFallout = BUILDER.comment("Сколько игровых дней держится радиация").defineInRange("falloutDays", 3, 0, 365);
        nukeEffect = BUILDER.comment("Эффект радиации: если есть в игре (Create Nuclear) — урон и защиту костюмом считает его мод.",
                "Иначе — своё отравление и слабость").define("radiationEffect", "createnuclear:radiation");
        nukeProtection = BUILDER.comment("Без эффекта Create Nuclear: в чём не страшно (шаблоны id, нужен полный комплект — 4 части)")
                .defineListAllowEmpty("fallbackProtection", List.of("createnuclear:*anti_radiation_*", "alexscaves:hazmat_*"),
                        () -> "alexscaves:hazmat_*", o -> o instanceof String);
        nukeShieldHeat = BUILDER.comment("Нагрев щитов у цели перед взрывом (× нагрев уровня: малый 1, средний 0,25, большой 0).",
                "1000 — малый и средний перегреваются и пропускают взрыв, большой держит").defineInRange("shieldHeat", 1000.0, 0.0, 100000.0);
        nukeShieldBlocks = BUILDER.comment("Щит не пускает радиацию в свою зону").define("shieldBlocksRadiation", false);
        // ракета (задача 22, продолжение, п. A): летит из объявленного направления, сбивают перехватчиками
        missileDistance = BUILDER.comment("С какого расстояния от цели летит ракета, блоки").defineInRange("missileDistance", 900.0, 100.0, 4000.0);
        missileHeight = BUILDER.comment("Высота полёта над целью, блоки; за столько же блоков до цели ракета пикирует под 45°.",
                "Небесный радар Create: Radars видит всё выше себя (сам — от Y 85), наземный — только ±radarYScanRange по высоте")
                .defineInRange("missileHeight", 90.0, 10.0, 250.0);
        missileSpeed = BUILDER.comment("Скорость ракеты, блоков за тик (1.5 = 30 блоков в секунду; 900 блоков — полминуты)")
                .defineInRange("missileSpeed", 1.5, 0.2, 8.0);
        interceptRadius = BUILDER.comment("Перехватчик срабатывает, если прошёл к ракете ближе стольких блоков").defineInRange("interceptRadius", 3.0, 0.5, 16.0);
        interceptHits = BUILDER.comment("Сколько перехватчиков нужно, чтобы сбить ракету").defineInRange("interceptHits", 1, 1, 50);
        interceptorTypes = BUILDER.comment("Чем ещё можно сбить (id типов снарядов), кроме снаряда-перехватчика Viva Core. Обычные попадания ракету не останавливают")
                .defineListAllowEmpty("interceptorTypes", List.of(), () -> "createbigcannons:flak_autocannon", o -> o instanceof String);
        warheadBreakable = BUILDER.comment("Неразорвавшуюся боеголовку можно сломать киркой и забрать. false — только взорвать сигналом редстоуна")
                .define("warheadBreakable", false);
        BUILDER.pop();

        BUILDER.comment("Финал обороны Земли: код ОРИОНа введён → заражённые машины → титан → вертолёт → последняя ракета.",
                "Каждый шаг ждёт победы в прошлом. Время идёт только с игроками в сети, день — 20 минут, сон его не двигает").push("defence");
        defenceOn = BUILDER.comment("false — цепочки нет, Земля спасена сразу после кода и Нексуса").define("enabled", true);
        defenceStart = BUILDER.comment("Через сколько минут после кода выходят первые машины").defineInRange("startMinutes", 3, 0, 1440);
        defenceKills = BUILDER.comment("Сколько машин разбить на каждого игрока, бывшего в сети в начале").defineInRange("killsPerPlayer", 8, 1, 200);
        defenceGroup = BUILDER.comment("Сколько машин выходит к игроку за раз").defineInRange("group", 3, 1, 20);
        defenceInterval = BUILDER.comment("Раз в сколько секунд").defineInRange("intervalSeconds", 60, 5, 3600);
        defenceNear = BUILDER.comment("Больше стольких машин обороны рядом с игроком не бывает").defineInRange("maxNear", 6, 1, 50);
        defenceMachines = BUILDER.comment("Какие машины: случайная из списка, повтор — чаще").defineListAllowEmpty("machines", List.of("infantry_light_infected",
                "infantry_light_infected", "infantry_heavy_infected", "scout_drone_infected", "mech_walker_infected"), () -> "infantry_light_infected", o -> o instanceof String);
        defenceTitan = BUILDER.comment("Сколько минут от победы над машинами до титана").defineInRange("titanMinutes", 40, 0, 10080);
        defenceGunship = BUILDER.comment("Сколько дней от победы над титаном до вертолёта").defineInRange("gunshipDays", 3, 0, 365);
        defenceNuke = BUILDER.comment("Отсчёт последней ракеты после победы над вертолётом, дни. Слова Живы говорят о неделе").defineInRange("nukeDays", 7, 1, 30);
        defenceWarn = BUILDER.comment("За сколько минут до титана и вертолёта предупреждает Жива").defineInRange("warnMinutes", 10, 0, 1440);
        defenceSoon = BUILDER.comment("За сколько минут до пуска ракеты Жива зовёт в укрытие").defineInRange("soonMinutes", 5, 1, 1440);
        BUILDER.pop();

        BUILDER.comment("Вспышка заражения рядом с игроками: мобы Spore (стадия sporeOpenStage) или, раньше, заражённые машины").push("outbreak");
        outbreakDays = BUILDER.comment("Длительность, игровые дни").defineInRange("days", 1, 1, 30);
        outbreakInterval = BUILDER.comment("Раз в сколько секунд — новая группа у каждого игрока").defineInRange("intervalSeconds", 120, 10, 3600);
        outbreakCount = BUILDER.comment("Сколько в группе").defineInRange("count", 3, 1, 20);
        outbreakMin = BUILDER.defineInRange("minDistance", 16, 4, 128);
        outbreakMax = BUILDER.defineInRange("maxDistance", 32, 8, 160);
        outbreakSpore = BUILDER.comment("Мобы Spore (id сущностей)").defineListAllowEmpty("sporeMobs", List.of("spore:inf_human",
                "spore:inf_villager", "spore:inf_husk", "spore:leaper", "spore:slasher", "spore:knight"), () -> "spore:inf_human", o -> o instanceof String);
        outbreakMachines = BUILDER.comment("До открытия Spore — заражённые машины").defineListAllowEmpty("machines",
                List.of("infantry_light_infected", "scout_drone_infected"), () -> "infantry_light_infected", o -> o instanceof String);
        BUILDER.pop();

        BUILDER.comment("«Фабрика вас заметила»: тревога лаборатории ОРИОНа на участке игрока и волна армии (только если армия активна)").push("noticed");
        noticedMinutes = BUILDER.comment("Сколько минут тревога держится").defineInRange("minutes", 20, 1, 1440);
        noticedAlarm = BUILDER.comment("Уровень тревоги 1–4").defineInRange("alarm", 3, 1, 4);
        BUILDER.pop();

        BUILDER.comment("Метеориты с пришельцами: падают вокруг игроков, вне щита — кратер, в нём руда по стадии и заражённые машины").push("meteor");
        meteorDays = BUILDER.defineInRange("days", 1, 1, 30);
        meteorInterval = BUILDER.comment("Раз в сколько секунд — попытка у каждого игрока").defineInRange("intervalSeconds", 180, 10, 3600);
        meteorChance = BUILDER.defineInRange("chance", 0.6, 0.0, 1.0);
        meteorMin = BUILDER.defineInRange("minDistance", 24, 8, 256);
        meteorMax = BUILDER.defineInRange("maxDistance", 64, 16, 512);
        meteorPower = BUILDER.comment("Сила взрыва при падении (4 — TNT)").defineInRange("power", 3.0, 0.0, 16.0);
        meteorAliens = BUILDER.comment("Сколько пришельцев в кратере").defineInRange("aliens", 0, 0, 10);
        meteorAlienTypes = BUILDER.comment("Пришельцы: машины ОРИОНа (id типа) — по умолчанию заражённые (лор: заражение из космоса)")
                .defineListAllowEmpty("alienTypes", List.of("infantry_light_infected", "scout_drone_infected"), () -> "infantry_light_infected",
                        o -> o instanceof String);
        meteorOres = BUILDER.comment("Сердце метеорита по стадии сервера: «стадия=блок|блок» (берётся строка самой высокой стадии ≤ текущей)")
                .defineListAllowEmpty("ores", List.of("1=minecraft:magma_block|minecraft:iron_ore|minecraft:coal_ore",
                        "2=minecraft:magma_block|minecraft:iron_ore|minecraft:gold_ore|minecraft:diamond_ore",
                        "3=minecraft:magma_block|minecraft:magma_block|minecraft:magma_block|minecraft:iron_ore|minecraft:iron_ore|minecraft:diamond_ore|minecraft:diamond_ore|minecraft:ancient_debris",
                        "4=minecraft:magma_block|minecraft:magma_block|minecraft:magma_block|minecraft:diamond_ore|minecraft:raw_iron_block|minecraft:raw_iron_block|minecraft:ancient_debris|minecraft:ancient_debris"), () -> "1=minecraft:magma_block", o -> o instanceof String);
        BUILDER.pop();

        BUILDER.comment("Полнолуние: луна полная, ночью враждебных мобов больше и они сильнее").push("fullmoon");
        moonNights = BUILDER.defineInRange("nights", 1, 1, 30);
        moonHealth = BUILDER.defineInRange("health", 1.25, 0.1, 10.0);
        moonDamage = BUILDER.defineInRange("damage", 1.25, 0.1, 10.0);
        moonSpeed = BUILDER.defineInRange("speed", 1.1, 0.1, 3.0);
        moonExtra = BUILDER.comment("Шанс, что с ночным мобом появится ещё один такой же").defineInRange("extraSpawnChance", 0.3, 0.0, 1.0);
        BUILDER.pop();

        BUILDER.comment("Правки рывков в чужих модах (docs/load-test.md). Каждую можно выключить на живом сервере: файл перечитывается сам").push("modFixes");
        fixShipAir = BUILDER.comment("Hostile Skies: ставить корабль без записей воздуха — меньше рывок при появлении").define("shipSkipAir", true);
        fixShipPreload = BUILDER.comment("Hostile Skies: читать шаблоны кораблей заранее в фоне — при запуске сервера и в начале «Мародёров»").define("shipPreload", true);
        fixArrows = BUILDER.comment("Не сохранять стрелы без предмета (Improved Mobs, заражённый игрок Spore): в файл они и так не попадают,",
                "но ошибка на каждую стоит около 40 мс в тике сохранения").define("skipBrokenArrows", true);
        BUILDER.pop();

        BUILDER.comment("«Новый снег» (newyear): снег, ёлка на площади деревни, подарок старосты, салют в полночь. Сам начинается по датам реального времени").push("newyear");
        newYearAuto = BUILDER.comment("Начинать самому в эти даты").define("auto", true);
        newYearFrom = BUILDER.comment("С какого дня (ММ-ДД), включительно").define("from", "12-30");
        newYearTo = BUILDER.comment("По какой день (ММ-ДД), включительно; раньше from — уже в следующем году").define("to", "01-02");
        newYearZone = BUILDER.comment("Часовой пояс дат и полуночи").define("zone", "+06:00");
        newYearSoon = BUILDER.comment("За сколько минут до полуночи позвать к ёлке").defineInRange("soonMinutes", 10, 0, 120);
        BUILDER.pop();

        BUILDER.comment("Вечный дождь или снег. Снег свой: ложится только на пустое место и после ивента убирается весь").push("weather");
        weatherDays = BUILDER.defineInRange("days", 10, 1, 60);
        weatherSnowMode = BUILDER.comment("snowfall — обычный снегопад;",
                "storm — снежная буря (гроза: молнии, тьма)").define("snowMode", "snowfall");
        weatherLayers = BUILDER.comment("До скольких слоёв ложится снег; у дверей — всегда один").defineInRange("snowLayers", 3, 1, 7);
        BUILDER.pop();

        BUILDER.comment("«Мародёры»: рейд мародёров на базу игрока с земли и корабли Hostile Skies с воздуха").push("marauders");
        marauderDays = BUILDER.comment("Сколько дней рейд ждёт и длится, потом мародёры уходят с награбленным").defineInRange("days", 2, 1, 365);
        marauderLevel = BUILDER.comment("Уровень наземного рейда по умолчанию (1–5), как у набега").defineInRange("level", 2, 1, 5);
        marauderShipCount = BUILDER.comment("Сколько кораблей прилетает (0 — только с земли)").defineInRange("shipCount", 3, 0, 8);
        marauderShips = BUILDER.comment("Корабли Hostile Skies по стадии сервера: «стадия=корабль|корабль» (строка самой высокой стадии ≤ текущей).",
                "Событие обходит protection.hostileSkiesRaidStage: та закрывает только случайные рейды самого мода")
                .defineListAllowEmpty("ships", List.of("1=hostile_skies:karve_t1|hostile_skies:lookout_t1|hostile_skies:outrider_t1",
                        "3=hostile_skies:outrider_t1|hostile_skies:graf_t2|hostile_skies:hirdskip_t2",
                        "5=hostile_skies:graf_t2|hostile_skies:hirdskip_t2|hostile_skies:sky_reaver_t3"), () -> "1=hostile_skies:karve_t1", o -> o instanceof String);
        marauderLootRadius = BUILDER.comment("В скольких блоках мародёр замечает сундук (под щитом — не замечает)").defineInRange("lootRadius", 24, 0, 64);
        marauderLootStacks = BUILDER.comment("Сколько стопок берёт за раз").defineInRange("lootStacks", 3, 1, 27);
        marauderCarryStacks = BUILDER.comment("Сколько стопок унесёт один мародёр; с убитого всё падает").defineInRange("carryStacks", 9, 1, 54);
        BUILDER.pop();

        BUILDER.comment("События по порогам знаний (заметка 20, п. 4). Условия считаются при изучении знания и раз в игровой день").push("story");
        storyOn = BUILDER.comment("Выключить совсем; на вечер — /viva admin event pause").define("enabled", true);
        STORY_TABLE = BUILDER.comment("стадия|процент умений стадии|первый раз|пул случайных через запятую (*вес, по умолчанию 1)",
                        "Виды: zombie, bloodmoon, fullmoon, meteor, outbreak, noticed, marauders, raid, spring, nuke, boss или boss:<id>,",
                        "weather:rain, weather:snow; army — включить армию ОРИОНа. 0 % — сразу при открытии стадии")
                .defineListAllowEmpty("table", STORY_TABLE_DEFAULT, () -> "1|50|fullmoon|fullmoon", o -> o instanceof String);
        storyWarn = BUILDER.comment("За сколько минут до начала Жива предупреждает близких ей игроков").defineInRange("warnMinutes", 10, 1, 600);
        storyChance = BUILDER.comment("Шанс случайного события на рассвете").defineInRange("chance", 0.25, 0.0, 1.0);
        storyGap = BUILDER.comment("Не меньше стольких игровых дней после прошлого события").defineInRange("gapDays", 3, 0, 1000);
        storyPlayers = BUILDER.comment("Случайное — только если в сети столько игроков («первому разу» хватает одного)").defineInRange("minPlayers", 1, 1, 100);
        storySmall = BUILDER.comment("Малые события: идут — большому не мешают. Остальные — по одному").defineListAllowEmpty("small",
                List.of("spring", "weather", "fullmoon"), () -> "spring", o -> o instanceof String);
        BUILDER.pop();
    }

    // --- страницы знаний с боссов и из сундуков (задача 23, п. 2) ---
    /** Открыты для тестов. */
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> PAGE_MOBS, PAGE_CHESTS;

    static {
        BUILDER.comment("Страницы знаний: случайное знание, которого у игрока ещё нет (текущая стадия, потом прошлые)").push("knowledge_pages");
        PAGE_MOBS = BUILDER.comment("id моба|шанс|сколько страниц|не меньше здоровья (чтобы детёныши драконов не считались). Ручные не считаются")
                .defineListAllowEmpty("mobs", List.of(
                        "block_factorys_bosses:yeti|1|1", "block_factorys_bosses:sandworm|1|1", "block_factorys_bosses:underworld_knight|1|2",
                        "block_factorys_bosses:infernal_dragon|1|2", "block_factorys_bosses:kraken|1|2", "block_factorys_bosses:pirate_captain|0.5|1",
                        "iceandfire:fire_dragon|1|1|200", "iceandfire:ice_dragon|1|1|200", "iceandfire:lightning_dragon|1|1|200",
                        "iceandfire:hydra|1|1", "iceandfire:cyclops|0.5|1", "iceandfire:gorgon|0.5|1",
                        "vivacore:core_guardian|1|2", "vivacore:mech_titan|1|3",
                        "aether:slider|1|1", "aether:valkyrie_queen|1|1", "aether:sun_spirit|1|2", "deep_aether:eots_controller|1|2",
                        "minecraft:elder_guardian|0.5|1", "minecraft:warden|1|1", "minecraft:wither|1|1"),
                        () -> "minecraft:wither|1|1", o -> o instanceof String);
        PAGE_CHESTS = BUILDER.comment("начало id таблицы добычи сундука|шанс одной страницы; считается первая подходящая строка")
                .defineListAllowEmpty("chests", List.of(
                        "iceandfire:chest/village|0", "iceandfire:chest/|0.35",
                        "aether:chests/dungeon/|0.3", "deep_aether:chests/dungeon/|0.3",
                        "alexscaves:chests/|0.3", "block_factorys_bosses:chests/|0.3", "vivacore:chests/|0.25"),
                        () -> "minecraft:chests/simple_dungeon|0.1", o -> o instanceof String);
        BUILDER.pop();
    }

    public static java.util.List<? extends String> pageMobs() { return c(PAGE_MOBS); }
    public static java.util.List<? extends String> pageChests() { return c(PAGE_CHESTS); }

    // --- испытание стадии 3 «стержни ифрита» (проверка Батыра 21.12, часть C) ---
    public static final ModConfigSpec.BooleanValue ROD_TRIAL_ENABLED;
    public static final ModConfigSpec.ConfigValue<String> ROD_TRIAL_ITEM;
    public static final ModConfigSpec.IntValue ROD_TRIAL_COUNT;

    static {
        BUILDER.comment("Испытание стадии 3: сервер вместе сдаёт предметы в терминал на месте крушения (ПКМ, воронка, Create).",
                "Набрано count и известно knowledge.trialPercent знаний стадии 3 — стадия 4 открывается сама").push("rodTrial");
        ROD_TRIAL_ENABLED = BUILDER.define("enabled", true);
        ROD_TRIAL_ITEM = BUILDER.comment("Что сдают").define("item", "minecraft:blaze_rod");
        ROD_TRIAL_COUNT = BUILDER.comment("Сколько нужно на весь сервер").defineInRange("count", 20, 1, 100000);
        BUILDER.pop();
    }

    // --- общий проект «Пусковой комплекс» (задача 23, п. 6) ---
    private static final ModConfigSpec.BooleanValue projectEnabled;
    private static final ModConfigSpec.IntValue projectBondPerLine, projectCoinsPerLine, projectDailyCoins;
    /** Открыты для тестов. */
    public static final ModConfigSpec.EnumValue<dev.rezus.vivacore.project.Project.Mode> PROJECT_MODE;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> PROJECT_NEEDS;

    static {
        BUILDER.comment("Общий проект стадии 4 «Пусковой комплекс»").push("project");
        projectEnabled = BUILDER.define("enabled", true);
        PROJECT_MODE = BUILDER.comment("Что даёт «Пуск»: PART — открывает стадию 5, когда пройден ещё и порог знаний стадии 4 (решение Батыра 20.12);",
                        "STAGE — открывает сразу, знания не важны; NONE — ничего")
                .defineEnum("mode", dev.rezus.vivacore.project.Project.Mode.PART);
        PROJECT_NEEDS = BUILDER.comment("фаза|предмет или #тег|сколько. Порядок фаз — по первой строке. Названия — lang vivacore.project.phase.<фаза>.",
                        "Закрытое на стадии 4 покажет /viva admin project status")
                .defineListAllowEmpty("needs", List.of(
                        "foundation|create:brass_casing|256", "foundation|create:andesite_alloy|512", "foundation|#c:concretes|1024", "foundation|create:iron_sheet|512",
                        "foundation|create:sturdy_sheet|64",
                        "engine|iceandfire:fire_dragon_heart|1", "engine|iceandfire:ice_dragon_heart|1", "engine|iceandfire:lightning_dragon_heart|1",
                        "engine|minecraft:blaze_rod|64", "engine|create:precision_mechanism|64", "engine|aeronautics:levitite|32",
                        "navigation|create_radar:radar_bearing|2", "navigation|create_radar:radar_receiver_block|4", "navigation|create_radar:radar_dish_block|8",
                        "navigation|vivacore:combat_chip|16", "navigation|vivacore:servo|32", "navigation|create:brass_ingot|512",
                        "defense|vivacore:shield_medium|1", "defense|vivacore:interceptor_round|8", "defense|createbigcannons:he_shell|32",
                        "defense|createbigcannons:ap_shell|32"), () -> "foundation|minecraft:stone|64", o -> o instanceof String);
        projectBondPerLine = BUILDER.comment("Очков близости с Живой за целиком сданную строку (за часть — доля)").defineInRange("bondPerLine", 4, 0, 1000);
        projectCoinsPerLine = BUILDER.comment("Шпор за целиком сданную строку").defineInRange("coinsPerLine", 48, 0, 100000);
        projectDailyCoins = BUILDER.comment("Не больше стольких шпор за вклад на игрока в день").defineInRange("dailyCoins", 96, 0, 100000);
        BUILDER.pop();
    }

    public static boolean projectEnabled() { return c(projectEnabled); }
    public static dev.rezus.vivacore.project.Project.Mode projectMode() { return c(PROJECT_MODE); }
    public static java.util.List<? extends String> projectNeeds() { return c(PROJECT_NEEDS); }
    public static int projectBondPerLine() { return i(projectBondPerLine); }
    public static int projectCoinsPerLine() { return i(projectCoinsPerLine); }
    public static int projectDailyCoins() { return i(projectDailyCoins); }

    // --- деревня фелинов, староста, магия (задача 24) ---
    private static final ModConfigSpec.BooleanValue villageRespawn, villageProtect, villageMagicTome;
    private static final ModConfigSpec.IntValue villageRadius, villageLeadMinutes, villageMagicStage, villageLeadStop;
    /** Открыта для тестов. */
    public static final ModConfigSpec.IntValue VILLAGE_INTRO_SECONDS;
    /** Открыта для тестов. */
    public static final ModConfigSpec.IntValue VILLAGE_MAGIC_ORDERS;

    static {
        BUILDER.comment("Деревня фелинов: точку, коробку и старосту ставит оператор (/viva admin village, /viva admin elder)").push("village");
        villageRespawn = BUILDER.comment("Игрок без своей кровати возрождается в деревне. Общий спавн мира остаётся у капсулы").define("respawn", true);
        villageProtect = BUILDER.comment("Коробка деревни под защитой, как постройки (нужна и protection.enabled)").define("protect", true);
        villageRadius = BUILDER.comment("Ближе стольких блоков к точке игрок «дошёл до деревни»").defineInRange("radius", 24, 4, 256);
        villageLeadMinutes = BUILDER.comment("Сколько минут за один заход кот ведёт новичка к деревне; 0 — не ведёт, только метка").defineInRange("leadMinutes", 20, 0, 240);
        VILLAGE_INTRO_SECONDS = BUILDER.comment("Первая встреча после пробуждения: кот пугается, здоровается, рассказывает про ночь — по строке раз в столько секунд, потом ведёт к старосте; 0 — без разговора")
                .defineInRange("introSeconds", 5, 0, 60);
        villageLeadStop = BUILDER.comment("Кот ведёт к старосте (нет старосты — к точке деревни) и останавливается в стольких блоках от него").defineInRange("leadStop", 4, 1, 64);
        VILLAGE_MAGIC_ORDERS = BUILDER.comment("После стольких сданных заказов деревни староста учит «Дружбе — это магия»").defineInRange("magicOrders", 16, 0, 10000);
        villageMagicStage = BUILDER.comment("…и не раньше этой стадии сервера").defineInRange("magicStage", 2, 1, 5);
        villageMagicTome = BUILDER.comment("Вместе со знанием дать книгу знаков").define("magicTome", true);
        BUILDER.pop();
    }

    public static boolean villageRespawn() { return c(villageRespawn); }
    public static boolean villageProtect() { return c(villageProtect); }
    public static int eventVillageMargin() { return i(eventVillageMargin); }
    public static int villageRadius() { return i(villageRadius); }
    public static int villageLeadMinutes() { return i(villageLeadMinutes); }
    public static int villageIntroSeconds() { return i(VILLAGE_INTRO_SECONDS); }
    public static int villageLeadStop() { return i(villageLeadStop); }
    public static int villageMagicOrders() { return i(VILLAGE_MAGIC_ORDERS); }
    public static int villageMagicStage() { return i(villageMagicStage); }
    public static boolean villageMagicTome() { return c(villageMagicTome); }

    // --- репутация в деревне (проверка Батыра 21.12, п. 7–8) ---
    /** Открыты для тестов. */
    public static final ModConfigSpec.BooleanValue REPUTATION_ENABLED, REPUTATION_IGNORE_CREATIVE;
    public static final ModConfigSpec.IntValue REPUTATION_START, REPUTATION_MAX, REPUTATION_DAILY, REPUTATION_DAILY_CAP, REPUTATION_MAGIC_RESTORE,
            REPUTATION_BREAK_VILLAGE, REPUTATION_BREAK_OTHERS, REPUTATION_BREAK_GIFT, REPUTATION_GIFT_LOST, REPUTATION_HIT_CAT, REPUTATION_HIT_VILLAGE_CAT,
            REPUTATION_ORDER, REPUTATION_ORDER_PER_DAY, REPUTATION_ELDER_GIFT, REPUTATION_ELDER_GIFTS_PER_DAY, REPUTATION_GIFT_MOVE_MINUTES, REPUTATION_LIGHTNING_DAYS,
            REPUTATION_LIGHTNING_MARGIN, REPUTATION_PATH_MAX, VILLAGE_CAT_HURT;
    public static final ModConfigSpec.DoubleValue REPUTATION_LIGHTNING_DAMAGE, REPUTATION_FRIEND_GIFT_CHANCE;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends Integer>> REPUTATION_LEVELS;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> REPUTATION_PATH_BLOCKS;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends Double>> REPUTATION_PRICES;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> REPUTATION_NATURE, REPUTATION_STRANGER_ITEMS, REPUTATION_ELDER_GIFTS,
            REPUTATION_FRIEND_GIFTS;

    static {
        BUILDER.comment("Репутация игрока в деревне фелинов: 0–100. Здания и дорожки размечает оператор (/viva admin village building|path)")
                .push("reputation");
        REPUTATION_ENABLED = BUILDER.comment("Включена ли репутация").define("enabled", true);
        REPUTATION_START = BUILDER.comment("С какой репутации начинает новый игрок").defineInRange("start", 50, 0, 100);
        REPUTATION_MAX = BUILDER.comment("Потолок репутации").defineInRange("max", 100, 1, 100);
        REPUTATION_LEVELS = BUILDER.comment("Пороги уровней, по убыванию: «Друг» от первого, «Свой» от второго, «Холодно» от третьего, «Чужак» от четвёртого, ниже — «Изгой»")
                .defineList("levels", java.util.List.of(80, 30, 15, 5), () -> 0, o -> o instanceof Integer);
        REPUTATION_PRICES = BUILDER.comment("Цены лавки по уровням «Друг», «Свой», «Холодно», «Чужак» (множитель; у «Изгоя» лавка закрыта)")
                .defineList("prices", java.util.List.of(0.9, 1.0, 1.25, 1.5), () -> 1.0, o -> o instanceof Double);
        REPUTATION_STRANGER_ITEMS = BUILDER.comment("Что лавка продаёт «Чужаку» (сырьё первой стадии): id предмета")
                .defineListAllowEmpty("strangerItems", java.util.List.of("minecraft:cobblestone", "minecraft:andesite", "minecraft:oak_log", "minecraft:coal",
                        "minecraft:wheat", "minecraft:copper_ingot"), () -> "", o -> o instanceof String);
        REPUTATION_IGNORE_CREATIVE = BUILDER.comment("Игроки в творческом режиме (строители деревни) репутацию за блоки и котов не теряют")
                .define("ignoreCreative", true);
        REPUTATION_NATURE = BUILDER.comment("Внутри размеченных зданий это всегда природа, ломать можно: id блока или #тег")
                .defineListAllowEmpty("nature", java.util.List.of("minecraft:dirt", "minecraft:grass_block", "minecraft:podzol", "minecraft:coarse_dirt",
                        "minecraft:rooted_dirt", "minecraft:mud", "minecraft:moss_block", "minecraft:moss_carpet", "#minecraft:sand", "minecraft:snow",
                        "minecraft:snow_block", "#minecraft:flowers", "minecraft:short_grass", "minecraft:tall_grass", "minecraft:fern",
                        "minecraft:large_fern", "#minecraft:leaves", "#minecraft:saplings"), () -> "", o -> o instanceof String);
        REPUTATION_BREAK_VILLAGE = BUILDER.comment("Минус за блок здания или дорожки деревни").defineInRange("breakVillage", 2, 0, 100);
        REPUTATION_BREAK_OTHERS = BUILDER.comment("Минус за чужой поставленный блок в деревне").defineInRange("breakOthers", 2, 0, 100);
        REPUTATION_BREAK_GIFT = BUILDER.comment("Минус за чужой подарок деревне").defineInRange("breakGift", 4, 0, 100);
        REPUTATION_GIFT_LOST = BUILDER.comment("Минус, если свой подарок убрал и не поставил снова").defineInRange("giftLost", 5, 0, 100);
        REPUTATION_GIFT_MOVE_MINUTES = BUILDER.comment("Сколько минут дано, чтобы поставить убранный подарок снова где угодно в деревне")
                .defineInRange("giftMoveMinutes", 10, 1, 1440);
        REPUTATION_HIT_CAT = BUILDER.comment("Минус за удар по коту в деревне (не жителю)").defineInRange("hitCat", 3, 0, 100);
        REPUTATION_HIT_VILLAGE_CAT = BUILDER.comment("Минус за удар игрока по старосте или жителю деревни").defineInRange("hitVillageCat", 6, 0, 100);
        VILLAGE_CAT_HURT = BUILDER.comment("Столько урона в сумме — и кот деревни исчезает и появляется у своего дома (староста — на своём месте) целым")
                .defineInRange("villageCatHurt", 30, 1, 10000);
        REPUTATION_ORDER = BUILDER.comment("Плюс за сданный заказ деревни").defineInRange("order", 2, 0, 100);
        REPUTATION_ORDER_PER_DAY = BUILDER.comment("Сколько репутации за заказы игрок получает в игровой день (обычные, срочные и подарок деревне — в один счёт). Сверх — заказ засчитан и оплачен, репутация не растёт. 0 — без предела")
                .defineInRange("orderPerDay", 4, 0, 1000);
        REPUTATION_ELDER_GIFT = BUILDER.comment("Плюс за угощение старосте").defineInRange("elderGift", 1, 0, 100);
        REPUTATION_ELDER_GIFTS_PER_DAY = BUILDER.comment("Сколько угощений в игровой день староста принимает с плюсом").defineInRange("elderGiftsPerDay", 1, 0, 64);
        REPUTATION_ELDER_GIFTS = BUILDER.comment("Чем можно угостить старосту").defineListAllowEmpty("elderGifts", java.util.List.of("minecraft:cod",
                "minecraft:salmon", "minecraft:cooked_cod", "minecraft:cooked_salmon", "minecraft:tropical_fish"), () -> "", o -> o instanceof String);
        REPUTATION_DAILY = BUILDER.comment("Плюс за каждый игровой день сам собой…").defineInRange("daily", 1, 0, 100);
        REPUTATION_DAILY_CAP = BUILDER.comment("…но только до этой репутации").defineInRange("dailyCap", 30, 0, 100);
        REPUTATION_MAGIC_RESTORE = BUILDER.comment("Упал до «Изгоя» — «Дружба — это магия» не работает, пока репутация не поднимется до стольких")
                .defineInRange("magicRestore", 15, 0, 100);
        REPUTATION_LIGHTNING_DAYS = BUILDER.comment("«Изгой» у деревни: молния без огня не чаще раза в столько игровых дней").defineInRange("lightningDays", 2, 1, 100);
        REPUTATION_LIGHTNING_MARGIN = BUILDER.comment("…когда подошёл к деревне ближе стольких блоков").defineInRange("lightningMargin", 16, 0, 256);
        REPUTATION_LIGHTNING_DAMAGE = BUILDER.comment("…и сколько урона она наносит").defineInRange("lightningDamage", 4.0, 0, 100);
        REPUTATION_FRIEND_GIFT_CHANCE = BUILDER.comment("«Друг»: шанс подарка от деревни при первом заходе за игровой день").defineInRange("friendGiftChance", 0.25, 0, 1);
        REPUTATION_FRIEND_GIFTS = BUILDER.comment("Подарки «Другу»: id|сколько").defineListAllowEmpty("friendGifts", java.util.List.of("minecraft:cooked_cod|3",
                "minecraft:bread|4", "minecraft:string|6", "minecraft:feather|4"), () -> "", o -> o instanceof String);
        REPUTATION_PATH_BLOCKS = BUILDER.comment("Блоки дорожки (/viva admin village path): один набор, любой из них продолжает дорожку. id блока или #тег")
                .defineListAllowEmpty("pathBlocks", java.util.List.of("minecraft:gravel", "supplementaries:gravel_bricks", "minecraft:dirt_path"),
                        () -> "", o -> o instanceof String);
        REPUTATION_PATH_MAX = BUILDER.comment("Сколько блоков самое большее берёт одна дорожка (/viva admin village path)").defineInRange("pathMax", 4096, 1, 65536);
        BUILDER.pop();
    }

    // --- заказы деревни (задача 23, п. 4) ---
    private static final ModConfigSpec.BooleanValue ordersEnabled, ordersShared;
    private static final ModConfigSpec.IntValue ordersPerDay, ordersDeliverRadius, ordersPerResident, ordersMin, ordersMax, ordersLongDays, ordersLongFrom;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends Integer>> ORDERS_DAILY_COINS;
    /** Открыта для тестов. */
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> ORDERS_POOL;

    static {
        BUILDER.comment("Заказы деревни: доска и староста").push("orders");
        ordersEnabled = BUILDER.define("enabled", true);
        ordersPerDay = BUILDER.comment("Заказов на игровой день, когда доска не общая (shared = false)").defineInRange("perDay", 4, 1, 12);
        ordersShared = BUILDER.comment("Общая доска (решение Батыра, 23.12): сдал один — заказ закрыт для всех, шпоры и репутация — ему, у остальных «сдал <ник>». Число заказов — по жителям")
                .define("shared", true);
        ordersPerResident = BUILDER.comment("Общая доска: заказов в день на одного жителя деревни").defineInRange("perResident", 1, 0, 10);
        ordersMin = BUILDER.comment("Общая доска: заказов в день не меньше").defineInRange("minPerDay", 8, 1, 64);
        ordersMax = BUILDER.comment("Общая доска: заказов в день не больше").defineInRange("maxPerDay", 15, 1, 64);
        ORDERS_DAILY_COINS = BUILDER.comment("Шпор за заказы на игрока в день, по стадиям 1–5. Лимит кончился — заказ всё равно засчитан")
                .defineListAllowEmpty("dailyCoins", List.of(28, 60, 76, 120, 160), () -> 24, o -> o instanceof Integer i && i >= 0);
        ordersDeliverRadius = BUILDER.comment("Посылка сдаётся ближе стольких блоков к месту").defineInRange("deliverRadius", 24, 4, 512);
        ordersLongDays = BUILDER.comment("Дальняя посылка: сколько игровых дней её ждут, считая с дня, когда её взял первый. 1 — только сегодня, как остальные заказы")
                .defineInRange("longDays", 5, 1, 100);
        ordersLongFrom = BUILDER.comment("Посылка дальняя, если до места от спавна мира не меньше стольких блоков").defineInRange("longFrom", 3000, 0, 60000000);
        ORDERS_POOL = BUILDER.comment("id|тип|стадия|цель|сколько|шпор. bring — предмет или #тег, place — блок (поставить в деревне; подарок — сверх perDay, раз за игру на игрока), kill — моб или мод:*, deliver — site:crash, site:lab,",
                        "point:<имя> (/viva admin board point set <имя>). Текст — lang vivacore.orders.<id> и .text; нет текста — видна только цель")
                .defineListAllowEmpty("pool", List.of(
                        "fish|bring|1|#minecraft:fishes|12|6",
                        "bread|bring|1|minecraft:bread|8|6",
                        "logs|bring|1|#minecraft:logs|32|6",
                        "coal|bring|1|minecraft:coal|16|6",
                        "wool|bring|1|#minecraft:wool|8|6",
                        "zombies|kill|1|minecraft:zombie|6|8",
                        "spiders|kill|1|minecraft:spider|4|8",
                        "bowl|deliver|1|site:crash|1|6",
                        "reeds|bring|1|minecraft:sugar_cane|16|6",
                        "craters|kill|1|minecraft:creeper|2|8",
                        "leather|bring|1|minecraft:leather|6|8",
                        "sample|deliver|1|site:crash|1|6",
                        "clay|bring|1|minecraft:clay_ball|32|6",
                        "ink|bring|1|minecraft:ink_sac|4|6",
                        "feathers|bring|1|minecraft:feather|12|6",
                        "bones|kill|1|minecraft:skeleton|4|8",
                        "gift_bed|place|1|minecraft:light_gray_bed|1|8",
                        "gift_flowers|place|1|minecraft:poppy|3|6",
                        "iron|bring|2|minecraft:iron_ingot|16|12",
                        "lanterns|bring|2|minecraft:lantern|6|12",
                        "honey|bring|2|minecraft:honey_bottle|4|14",
                        "skeletons|kill|2|minecraft:skeleton|10|12",
                        "creepers|kill|2|minecraft:creeper|4|14",
                        "witches|kill|2|minecraft:witch|2|16",
                        "candles|bring|2|#minecraft:candles|6|14",
                        "cake|bring|2|minecraft:cake|1|12",
                        "drowned|kill|2|minecraft:drowned|4|14",
                        "soup|bring|2|farmersdelight:vegetable_soup|2|14",
                        "letter|deliver|2|site:crash|1|12",
                        "knock|bring|2|minecraft:note_block|3|12",
                        "gift_shelf|place|2|minecraft:bookshelf|1|14",
                        "gift_chest|place|2|minecraft:chest|1|12",
                        "andesite|bring|3|create:andesite_alloy|32|20",
                        "flour|bring|3|create:wheat_flour|32|20",
                        "shafts|bring|3|create:shaft|64|18",
                        "endermen|kill|3|minecraft:enderman|5|22",
                        "pillagers|kill|3|minecraft:pillager|6|22",
                        "blanket|deliver|3|site:crash|1|16",
                        "teeth|bring|3|create:cogwheel|32|20",
                        "port_boxes|bring|3|create:cardboard|24|20",
                        "pink|bring|3|create:rose_quartz|4|20",
                        "diver|bring|3|create:copper_diving_helmet|1|20",
                        "sails|bring|3|create:white_sail|16|20",
                        "scythe|bring|3|create:mechanical_harvester|2|20",
                        "rods|bring|3|minecraft:blaze_rod|6|22",
                        "ghasts|kill|3|minecraft:ghast|2|24",
                        "gift_clock|place|3|create:cuckoo_clock|1|20",
                        "gift_bell|place|3|create:desk_bell|1|18",
                        "brass|bring|4|create:brass_ingot|32|30",
                        "tubes|bring|4|create:electron_tube|8|30",
                        "machines|kill|4|vivacore:*|4|40",
                        "sick|kill|4|spore:*|12|40",
                        "wither_bones|kill|4|minecraft:wither_skeleton|6|32",
                        "fish_far|deliver|4|site:lab|1|60",
                        "chocolate|bring|4|farmersdelight:chocolate_pie|3|30",
                        "radio|bring|4|simpleradio:walkie_talkie|2|32",
                        "balloon|bring|4|aeronautics:white_envelope|48|30",
                        "goggles|bring|4|aeronautics:aviators_goggles|1|28",
                        "servos|bring|4|vivacore:servo|4|30",
                        "eyes|kill|4|vivacore:scout_drone|3|32",
                        "hot_ditch|bring|4|minecraft:lava_bucket|3|32",
                        "dragon|bring|4|block_factorys_bosses:dragon_bone|2|34",
                        "scarf|deliver|4|site:crash|1|30",
                        "sentries|kill|4|vivacore:infantry_light|6|40",
                        "gift_lamp|place|4|create:rose_quartz_lamp|2|30",
                        "gift_big_bell|place|4|create:peculiar_bell|1|36",
                        "steel|bring|5|createnuclear:steel_ingot|16|50",
                        "apples|bring|5|minecraft:golden_apple|2|48",
                        "phantoms|kill|5|minecraft:phantom|6|48",
                        "machines_many|kill|5|vivacore:*|10|64",
                        "sick_bowl|deliver|5|site:nexus|1|76",
                        "three_knocks|deliver|5|site:lab|1|60",
                        "cloth|bring|5|createnuclear:white_cloth|32|46",
                        "lens|bring|5|createnuclear:reinforced_glass|4|48",
                        "starpaint|bring|5|aeronautics:pearlescent_levitite|4|50",
                        "fire_cake|bring|5|create:blaze_cake|4|46",
                        "tanks|kill|5|vivacore:tank|2|62",
                        "giant_roof|bring|5|vivacore:armor_plate|8|52",
                        "spare_plate|bring|5|farmersdelight:roast_chicken_block|1|44",
                        "atlas|bring|5|northstar:space_atlas|1|50",
                        "fog_lights|bring|5|minecraft:end_rod|16|46",
                        "gift_telescope|place|5|northstar:telescope|1|60",
                        "gift_moon|place|5|northstar:moon_stone|1|64",
                        "sick_many|kill|5|spore:*|25|60"), () -> "fish|bring|1|#minecraft:fishes|12|6", o -> o instanceof String);
        BUILDER.pop();
    }

    public static boolean ordersEnabled() { return c(ordersEnabled); }
    public static int ordersPerDay() { return i(ordersPerDay); }
    public static boolean ordersShared() { return c(ordersShared); }
    /** Для тестов: переключить общую доску. */
    public static final java.util.function.Consumer<Boolean> ORDERS_SHARED_TEST = v -> ordersShared.set(v);
    /** Для тестов: с какого расстояния посылка дальняя. */
    public static final java.util.function.Consumer<Integer> ORDERS_LONG_FROM_TEST = v -> ordersLongFrom.set(v);
    public static int ordersPerResident() { return i(ordersPerResident); }
    public static int ordersMin() { return i(ordersMin); }
    public static int ordersMax() { return i(ordersMax); }
    public static int ordersDeliverRadius() { return i(ordersDeliverRadius); }
    public static int ordersLongDays() { return i(ordersLongDays); }
    public static int ordersLongFrom() { return i(ordersLongFrom); }
    public static java.util.List<? extends Integer> ordersDailyCoins() { return c(ORDERS_DAILY_COINS); }
    public static java.util.List<? extends String> ordersPool() { return c(ORDERS_POOL); }

    // --- журнал Летописи (задача 23, п. 3) ---
    /** Открыта для тестов. */
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> JOURNAL_MOBS;
    private static final ModConfigSpec.DoubleValue journalNexusFactor, journalNexusRadius;

    static {
        BUILDER.comment("Журнал Летописи: записи ОРИОНа, экипажа, заражённых и Живы").push("journal");
        JOURNAL_MOBS = BUILDER.comment("моб|предмет|шанс: id или «мод:*», первая подходящая строка. Только если победил игрок (или его питомец)")
                .defineListAllowEmpty("mobs", List.of(
                        "vivacore:core_guardian|vivacore:memory_module|1", "vivacore:mech_titan|vivacore:memory_module|1",
                        "vivacore:swarm_unit|vivacore:memory_module|0", "vivacore:*|vivacore:memory_module|0.03",
                        "spore:*|vivacore:infected_diary|0.005"), () -> "vivacore:*|vivacore:memory_module|0.03", o -> o instanceof String);
        journalNexusRadius = BUILDER.comment("Ближе стольких блоков к Нексусу дневник заражённого падает чаще").defineInRange("nexusRadius", 1000.0, 0.0, 100000.0);
        journalNexusFactor = BUILDER.comment("Во сколько раз чаще").defineInRange("nexusFactor", 6.0, 1.0, 1000.0);
        BUILDER.pop();
    }

    public static java.util.List<? extends String> journalMobs() { return c(JOURNAL_MOBS); }
    public static double journalNexusFactor() { return d(journalNexusFactor); }
    public static double journalNexusRadius() { return d(journalNexusRadius); }

    // --- world: правила сервера сборки (задача 19) ---
    public static final ModConfigSpec.BooleanValue WORLD_KEEP_INVENTORY;

    static {
        BUILDER.comment("Правила сервера сборки").push("world");
        WORLD_KEEP_INVENTORY = BUILDER.comment("При каждом запуске сервера включать keepInventory (Батыр 15.12: вещи после смерти остаются,",
                        "модов-могил нет). false — правило не трогаем, оператор ставит сам")
                .define("keepInventory", true);
        BUILDER.pop();
    }

    // --- shield: блоки-щиты (задача 19, п. 4) ---
    public static final ModConfigSpec.IntValue[] SHIELD_CHUNK_RADIUS = new ModConfigSpec.IntValue[3];
    public static final ModConfigSpec.DoubleValue[] SHIELD_STRESS = new ModConfigSpec.DoubleValue[3];
    public static final ModConfigSpec.IntValue[] SHIELD_STAGE = new ModConfigSpec.IntValue[3];
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> SHIELD_HOSTILE_PROJECTILES;
    public static final ModConfigSpec.IntValue SHIELD_MIN_RPM, SHIELD_SCAN_INTERVAL, SHIELD_RING_INTERVAL, SHIELD_NOTIFY_INTERVAL;
    public static final ModConfigSpec.DoubleValue SHIELD_FLYER_DAMAGE;
    public static final ModConfigSpec.DoubleValue[] SHIELD_HEAT_MULT = new ModConfigSpec.DoubleValue[3];
    public static final ModConfigSpec.DoubleValue SHIELD_HEAT_MAX, SHIELD_HEAT_COOL, SHIELD_HEAT_PROJECTILE, SHIELD_HEAT_BULLET,
            SHIELD_HEAT_EXPLOSION, SHIELD_HEAT_FLYER;
    public static final ModConfigSpec.IntValue SHIELD_OVERHEAT_SECONDS;

    static {
        BUILDER.comment("Блоки-щиты: защита базы по чанкам. Работают от вращения Create (вал снизу) и берут нагрузку SU,",
                "как механизмы Create. Зона — квадрат чанков вокруг чанка щита на всю высоту мира. В зоне включённого щита",
                "мобы и Spore не ломают блоки, взрывы не трогают блоки, вражеские снаряды гаснут, пули армии обрываются",
                "о границу, летающие машины ОРИОНа получают урон").push("shield");
        String[] names = {"small", "medium", "large"};
        int[] chunkRadius = {1, 2, 3};
        double[] stress = {8, 16, 32};
        int[] stage = {3, 4, 5};
        double[] heatMult = {1.0, 0.25, 0.0};
        for (int i = 0; i < 3; i++) {
            BUILDER.push(names[i]);
            SHIELD_CHUNK_RADIUS[i] = BUILDER.comment("Зона в чанках от чанка щита: 0 — только свой чанк, 1 — 3×3, 2 — 5×5, 3 — 7×7")
                    .defineInRange("chunkRadius", chunkRadius[i], 0, 8);
            SHIELD_STRESS[i] = BUILDER.comment("Нагрузка, SU на 1 об/мин (как у механизмов Create: при 64 об/мин — ×64)")
                    .defineInRange("stressPerRpm", stress[i], 0.0, 1024.0);
            SHIELD_STAGE[i] = BUILDER.comment("С какой стадии сервера щит включается (раньше — стоит, но молчит)")
                    .defineInRange("stage", stage[i], 1, 5);
            SHIELD_HEAT_MULT[i] = BUILDER.comment("Множитель нагрева: 1 — полный, 0 — щит не перегревается (задача 20)")
                    .defineInRange("heatMultiplier", heatMult[i], 0.0, 10.0);
            BUILDER.pop();
        }
        SHIELD_MIN_RPM = BUILDER.comment("Щит включён, если вал крутится не медленнее, об/мин, и сеть не перегружена")
                .defineInRange("minRpm", 32, 1, 256);
        SHIELD_SCAN_INTERVAL = BUILDER.comment("Как часто искать вражеские снаряды и машины в зоне, тики")
                .defineInRange("scanInterval", 2, 1, 40);
        SHIELD_FLYER_DAMAGE = BUILDER.comment("Урон летающей машине ОРИОНа в зоне щита, в секунду")
                .defineInRange("flyerDamagePerSecond", 4.0, 0.0, 1000.0);
        SHIELD_HOSTILE_PROJECTILES = BUILDER.comment("Снаряды, которые щит гасит всегда, даже без хозяина-врага (id типа сущности).",
                        "Остальные гаснут, если их выпустил враждебный моб или машина ОРИОНа")
                .defineListAllowEmpty("hostileProjectiles", java.util.List.of("minecraft:fireball", "minecraft:small_fireball",
                        "minecraft:wither_skull", "minecraft:dragon_fireball", "minecraft:shulker_bullet", "iceandfire:fire_dragon_charge",
                        "iceandfire:ice_dragon_charge", "iceandfire:lightning_dragon_charge"), () -> "", o -> o instanceof String);
        SHIELD_RING_INTERVAL = BUILDER.comment("Как часто показывать границу зоны частицами на высоте щита, тики (0 — не показывать)")
                .defineInRange("ringInterval", 40, 0, 1200);
        SHIELD_NOTIFY_INTERVAL = BUILDER.comment("Как часто проверять, вошёл ли игрок под щит (строка над хотбаром), тики; 0 — не сообщать")
                .defineInRange("notifyInterval", 10, 0, 200);
        BUILDER.comment("Перегрев (задача 20): удары по щиту греют его, нагрев остывает; на пороге щит отключается",
                "на overheatSeconds — защита зоны снята целиком, потом включается сам. Нагрев умножается на heatMultiplier уровня").push("heat");
        SHIELD_HEAT_MAX = BUILDER.comment("Порог перегрева").defineInRange("max", 100.0, 1.0, 100000.0);
        SHIELD_HEAT_COOL = BUILDER.comment("Остывание в секунду").defineInRange("coolPerSecond", 2.0, 0.0, 10000.0);
        SHIELD_HEAT_PROJECTILE = BUILDER.comment("Погашенный снаряд (стрела, снаряд танка, ракета, огненный шар)")
                .defineInRange("projectile", 6.0, 0.0, 10000.0);
        SHIELD_HEAT_BULLET = BUILDER.comment("Пуля армии, оборванная о стену зоны").defineInRange("bullet", 1.0, 0.0, 10000.0);
        SHIELD_HEAT_EXPLOSION = BUILDER.comment("Взрыв, от которого уберегли блоки зоны").defineInRange("explosion", 10.0, 0.0, 10000.0);
        SHIELD_HEAT_FLYER = BUILDER.comment("Летающая машина в зоне (щит её жжёт), в секунду на машину")
                .defineInRange("flyerPerSecond", 3.0, 0.0, 10000.0);
        SHIELD_OVERHEAT_SECONDS = BUILDER.comment("Сколько секунд щит отключён после перегрева").defineInRange("overheatSeconds", 20, 1, 3600);
        BUILDER.pop();
        BUILDER.pop();
    }

    // --- zhivaStory: реплики Живы с первой минуты (docs/lore/new-texts.md, А) ---
    private static final ModConfigSpec.IntValue zhivaGapSeconds, zhivaNameMinutes, zhivaFriendRadius, zhivaBackDays, zhivaWorkHours, zhivaQuietDays, zhivaHomeRadius;

    static {
        BUILDER.comment("Жива говорит с первой минуты: первые реплики и стадии — по разу на игрока, остальное иногда").push("zhivaStory");
        zhivaGapSeconds = BUILDER.comment("Пауза после такой реплики до следующей, секунды").defineInRange("gapSeconds", 30, 0, 3600);
        ZHIVA_SPACE_GAP = BUILDER.comment("Перерыв между репликами Живы о небе после последней стадии, секунды").defineInRange("spaceGapSeconds", 240, 1, 36000);
        zhivaNameMinutes = BUILDER.comment("Через сколько минут игры Жива называет своё имя").defineInRange("nameMinutes", 10, 0, 10000);
        zhivaFriendRadius = BUILDER.comment("Другой игрок ближе стольких блоков — «рядом»").defineInRange("friendRadius", 16, 1, 256);
        zhivaBackDays = BUILDER.comment("«Тебя не было»: после стольких настоящих суток без входа").defineInRange("backDays", 3, 1, 1000);
        zhivaWorkHours = BUILDER.comment("«Ты давно на ногах»: после стольких часов игры без сна и еды").defineInRange("workHours", 2, 1, 1000);
        zhivaQuietDays = BUILDER.comment("«Послушай, как тихо»: вечером у своей кровати, не чаще раза в столько игровых дней").defineInRange("quietDays", 4, 1, 1000);
        zhivaHomeRadius = BUILDER.comment("Ближе стольких блоков к своей кровати игрок «дома»").defineInRange("homeRadius", 24, 1, 256);
        BUILDER.pop();
    }

    public static int zhivaGapSeconds() { return i(zhivaGapSeconds); }
    public static int zhivaNameMinutes() { return i(zhivaNameMinutes); }
    public static int zhivaFriendRadius() { return i(zhivaFriendRadius); }
    public static int zhivaBackDays() { return i(zhivaBackDays); }
    public static int zhivaWorkHours() { return i(zhivaWorkHours); }
    public static int zhivaQuietDays() { return i(zhivaQuietDays); }
    public static int zhivaHomeRadius() { return i(zhivaHomeRadius); }

    // --- рай закрыт до космоса, перезарядка магии (25.12) ---
    public static final ModConfigSpec.BooleanValue AETHER_OPEN;
    public static final ModConfigSpec.DoubleValue MAGIC_COOLDOWN;

    static {
        BUILDER.push("aether");
        AETHER_OPEN = BUILDER.comment("Открыт ли вход в рай (мод Aether). false — портал не зажигается и не уводит, выход из рая работает,",
                "умения рая не идут в долю изученного. Откроем вместе с космосом").define("open", false);
        BUILDER.pop();
        BUILDER.push("magic");
        MAGIC_COOLDOWN = BUILDER.comment("Перезарядка магии (Drawn Magic), секунды: одна на все знаки. Меньше, чем castCooldownTicks самого мода, не станет")
                .defineInRange("cooldownSeconds", 5.0, 0.0, 600.0);
        BUILDER.pop();
    }

    public static boolean aetherOpen() { return b(AETHER_OPEN); }
    public static double magicCooldownSeconds() { return d(MAGIC_COOLDOWN); }

    // --- zhivaBond: близость с Живой (задача 19, п. 11) ---
    public static final ModConfigSpec.IntValue BOND_POINTS_PER_KNOWLEDGE, BOND_POINTS_PER_ENCOUNTER, BOND_POINTS_PER_FEAT, BOND_WARN_LEVEL, BOND_GIFT_LEVEL, BOND_GIFT_DEEDS, BOND_GIFT_PLAY_MINUTES,
            BOND_COIN_LEVEL, BOND_COINS_FOR_KNOWLEDGE;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends Integer>> BOND_LEVELS, BOND_COIN_HOUR_CAP;
    public static final ModConfigSpec.ConfigValue<String> BOND_COIN_ITEM;

    static {
        BUILDER.comment("Близость с Живой: растёт с каждым новым знанием. Пока имплант вынут — Жива молчит,",
                "не дарит и не платит, но очки копятся").push("zhivaBond");
        BOND_POINTS_PER_KNOWLEDGE = BUILDER.comment("Очков за каждое новое умение").defineInRange("pointsPerKnowledge", 2, 0, 1000);
        BOND_POINTS_PER_ENCOUNTER = BUILDER.comment("Очков за встречу (знание о существе)").defineInRange("pointsPerEncounter", 1, 0, 1000);
        BOND_POINTS_PER_FEAT = BUILDER.comment("Очков за подвиг").defineInRange("pointsPerFeat", 5, 0, 1000);
        BOND_LEVELS = BUILDER.comment("Сколько очков нужно для уровня 1, 2, 3… (по возрастанию)")
                .defineList("levels", java.util.List.of(5, 20, 60, 140, 230, 330), () -> 10, o -> o instanceof Integer i && i > 0);
        BOND_WARN_LEVEL = BUILDER.comment("С какого уровня Жива предупреждает о ивенте, запущенном с задержкой")
                .defineInRange("warnLevel", 1, 0, 100);
        BOND_GIFT_LEVEL = BUILDER.comment("С какого уровня Жива дарит подарок. Что — таблицы vivacore:zhiva/gift_<уровень>;",
                        "нет таблицы уровня — берётся ближайшая ниже")
                .defineInRange("giftLevel", 2, 0, 100);
        // 25.12: имена новые нарочно — сохранённые на живом сервере giftCheckSeconds, coinsPerLevel, coinDailyCap больше ничего не значат
        BOND_GIFT_DEEDS = BUILDER.comment("Сколько дел нужно для подарка: сданный заказ, новое умение, подвиг — по одному. Впрок не копятся")
                .defineInRange("giftDeeds", 5, 0, 1000);
        BOND_GIFT_PLAY_MINUTES = BUILDER.comment("И не чаще раза в столько минут игры этого игрока (сон время не ускоряет)")
                .defineInRange("giftPlayMinutes", 60, 0, 100000);
        BOND_COIN_LEVEL = BUILDER.comment("С какого уровня Жива даёт монеты за новые знания").defineInRange("coinLevel", 1, 0, 100);
        BOND_COINS_FOR_KNOWLEDGE = BUILDER.comment("Монет за новое знание на каждый уровень близости (уровень 3 → ×3)")
                .defineInRange("coinsForKnowledge", 1, 0, 1000);
        BOND_COIN_HOUR_CAP = BUILDER.comment("Не больше стольких монет за час игры этого игрока — на стадиях 1, 2, 3… Дальше списка — последнее число")
                .defineList("coinHourCap", java.util.List.of(3, 4, 6, 10, 14), () -> 3, o -> o instanceof Integer i && i >= 0);
        BOND_COIN_ITEM = BUILDER.comment("Предмет-монета (Numismatics: spur = 1, bevel = 8, sprocket = 16, cog = 64).",
                        "Нет такого предмета в игре — монет нет").define("coinItem", "numismatics:spur");
        BUILDER.pop();
    }

    // --- shop: магазин Numismatics на спавне (задача 19, п. 5) ---
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> SHOP_ENTRIES;
    public static final ModConfigSpec.IntValue SHOP_SYNC_SECONDS;

    static {
        BUILDER.comment("Магазин: ряд творческих автоматов Numismatics (/viva admin shop place). Товар, закрытый знаниями выше",
                "стадии сервера, не продаётся (автомат пустой)").push("shop");
        SHOP_ENTRIES = BUILDER.comment("Строка: режим|предмет|штук за сделку|цена в шпорах|сделок на игрока в игровой день (0 — без лимита).",
                        "sell — автомат продаёт игроку, buy — покупает у игрока (источник денег).",
                        "Монеты: spur 1, bevel 8, sprocket 16, cog 64, crown 512, sun 4096 шпор. Порядок строк = порядок автоматов")
                .defineList("entries", java.util.List.of(
                        "sell|minecraft:andesite|64|4|8",
                        "sell|minecraft:cobblestone|64|2|8",
                        "sell|minecraft:oak_log|32|7|8",
                        "sell|minecraft:coal|32|12|6",
                        "sell|minecraft:copper_ingot|32|8|4",
                        "sell|create:zinc_ingot|16|8|4",
                        "sell|minecraft:iron_ingot|16|14|4",
                        "sell|create:andesite_alloy|16|11|4",
                        "sell|minecraft:bread|16|10|4",
                        "sell|vivacore:combat_chip|1|40|2",
                        "sell|vivacore:servo|4|32|2",
                        "sell|vivacore:optical_sensor|1|24|2",
                        "sell|vivacore:nanite_suspension|1|24|2",
                        "sell|vivacore:power_actuator|1|40|1",
                        "sell|vivacore:turbine_module|1|48|1",
                        "sell|vivacore:armor_plate|2|48|1",
                        "sell|minecraft:name_tag|1|24|1",
                        "sell|minecraft:experience_bottle|16|40|2",
                        "sell|minecraft:sponge|4|48|1",
                        "sell|minecraft:totem_of_undying|1|160|1",
                        "sell|minecraft:enchanted_golden_apple|1|320|1",
                        "sell|create:brass_ingot|16|24|2",
                        "sell|minecraft:ender_pearl|4|16|2",
                        "sell|rubberworks:rubber|16|8|4",
                        "buy|minecraft:rotten_flesh|32|1|2",
                        "buy|minecraft:bone|32|2|1",
                        "buy|minecraft:wheat|32|2|1",
                        "buy|minecraft:kelp|64|1|2"),
                        () -> "sell|minecraft:stone|64|2|8", o -> o instanceof String s && dev.rezus.vivacore.shop.ShopEntry.parse(s) != null);
        SHOP_SYNC_SECONDS = BUILDER.comment("Как часто переписывать автоматам товар и цену (и проверять стадию), секунды")
                .defineInRange("syncSeconds", 5, 1, 3600);
        BUILDER.pop();
    }

    // --- cyberCapacity: вместимость Chromeware от знаний и стадий (задача 19, п. 13) ---
    public static final ModConfigSpec.BooleanValue CYBER_ENABLED;
    public static final ModConfigSpec.BooleanValue MOB_CHROME_ENABLED, MOB_CHROME_STRIP_OLD;
    public static final ModConfigSpec.DoubleValue MOB_CHROME_MAX_SHARE;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> MOB_CHROME_SETTINGS;
    public static final ModConfigSpec.IntValue CYBER_START, CYBER_KNOWLEDGE_TENTHS, CYBER_ENCOUNTER_TENTHS, CYBER_FEAT_TENTHS, CYBER_CREATE_PERCENT, CYBER_SYNC_SECONDS;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends Integer>> CYBER_STAGE_BONUS;

    static {
        BUILDER.comment("Мобы с имплантами Chromeware: не убивают игрока одним ударом").push("mobChrome");
        MOB_CHROME_ENABLED = BUILDER.comment("Выкл — мобами с имплантами управляет только сам Chromeware").define("enabled", true);
        MOB_CHROME_MAX_SHARE = BUILDER.comment("Один такой моб снимает с игрока за секунду не больше этой доли полного здоровья, уже после брони")
                .defineInRange("maxSharePerSecond", 0.25, 0.0, 1.0);
        MOB_CHROME_STRIP_OLD = BUILDER.comment("Снимать импланты с враждебных мобов без имени, сохранённых в мире до этой правки").define("stripOld", true);
        MOB_CHROME_SETTINGS = BUILDER.comment("Настройки Chromeware, которые Viva Core ставит при запуске сервера: «раздел.ключ=число». Файл Chromeware не меняется")
                .defineListAllowEmpty("settings", java.util.List.of(
                        "chromed_mobs.tier_3_chance=0", "chromed_mobs.tier_4_chance=0", "chromed_mobs.tier_5_chance=0",
                        "chromed_mobs.world_level.tier_3_chance=0", "chromed_mobs.world_level.tier_4_chance=0", "chromed_mobs.world_level.tier_5_chance=0",
                        "chromed_mobs.sandevistan_chance=0", "chromed_mobs.cyberpsycho_chance=0", "chromed_mobs.boss_spawn_multiplier=0"), () -> "",
                        o -> o instanceof String t && t.matches("[a-z0-9_.]+\\s*=\\s*[0-9]*\\.?[0-9]+"));
        BUILDER.pop();
        BUILDER.comment("Вместимость имплантов Chromeware: Viva Core сам ставит игроку базу и бонус.",
                "База = start + (умения × knowledgeTenths + встречи × encounterTenths + подвиги × featTenths) / 10 (вниз до целого) + stageBonus[стадия сервера − 1].",
                "Бонус = задачи Create × 5 (так считает Chromeware) × createPercent / 100.",
                "Конечности, компрессор хрома, навык и прочее Chromeware прибавляет сверху сам").push("cyberCapacity");
        CYBER_ENABLED = BUILDER.comment("Выкл — вместимостью снова управляет только Chromeware (starting_capacity)").define("enabled", true);
        CYBER_START = BUILDER.comment("Стартовая вместимость").defineInRange("start", 15, 0, 10000);
        CYBER_KNOWLEDGE_TENTHS = BUILDER.comment("Десятых долей за каждое умение (4 = +0,4)")
                .defineInRange("knowledgeTenths", 4, 0, 1000);
        CYBER_ENCOUNTER_TENTHS = BUILDER.comment("Десятых долей за встречу (1 = +0,1)").defineInRange("encounterTenths", 1, 0, 1000);
        CYBER_FEAT_TENTHS = BUILDER.comment("Десятых долей за подвиг (10 = +1)").defineInRange("featTenths", 10, 0, 1000);
        CYBER_STAGE_BONUS = BUILDER.comment("Бонус на стадиях 1, 2, 3, 4, 5 (не накопительно: значение для текущей стадии)")
                .defineList("stageBonus", java.util.List.of(0, 5, 15, 35, 55), () -> 0, o -> o instanceof Integer i && i >= 0);
        CYBER_CREATE_PERCENT = BUILDER.comment("Сколько процентов бонуса Chromeware за задачи Create оставить (68 задач × 5 = до 340)")
                .defineInRange("createPercent", 20, 0, 100);
        CYBER_SYNC_SECONDS = BUILDER.comment("Как часто пересчитывать (кроме событий: новое знание, вход, достижение)")
                .defineInRange("syncSeconds", 10, 1, 3600);
        BUILDER.pop();

        BUILDER.comment("Заражение планет (заметка 04, docs/knowledge/moon-numbers.md). Цель, состав и награды каждой планеты — в данных: data/vivacore/planets").push("planets");
        PLANETS_ENABLED = BUILDER.comment("Включено ли заражение планет: карта неба, /viva return, сигнал, предупреждения перед взлётом.",
                "Выключено, пока весь полёт на Луну не проверен в игре (30.12). Ракеты с Земли тогда не стартуют, см. launchWhileDisabled").define("enabled", false);
        PLANETS_LAUNCH = BUILDER.comment("Пускать ли ракеты из обычного мира, пока заражение планет выключено (enabled = false). false — ракета не начнёт отсчёт,",
                "пилоту скажут, что дорога откроется позже. Домой с любой планеты лететь можно всегда. При enabled = true не действует").define("launchWhileDisabled", false);
        PLANETS_STAGE = BUILDER.comment("С какой стадии сервера открыта карта неба").defineInRange("stage", 5, 1, 5);
        PLANETS_REGROW_DAYS = BUILDER.comment("За сколько игровых дней (по 24 000 тиков сервера) болезнь пустой планеты вырастает на 1 %").defineInRange("regrowDays", 20.0, 0.01, 100000.0);
        PLANETS_REGROW_TELL = BUILDER.comment("На сколько процентов болезнь должна вырасти, чтобы об этом сказали в чате").defineInRange("regrowTell", 5.0, 0.1, 100.0);
        PLANETS_SCORE_DISTANCE = BUILDER.comment("Очки идут, только если игрок ближе этого к погибшему").defineInRange("scoreDistance", 128.0, 1.0, 1024.0);
        PLANETS_SPAWN_MIN = BUILDER.comment("Заражённые встают не ближе этого к игроку, блоки").defineInRange("spawnMin", 28, 8, 128);
        PLANETS_SPAWN_MAX = BUILDER.comment("И не дальше этого").defineInRange("spawnMax", 64, 8, 128);
        PLANETS_SPAWNS = BUILDER.comment("Сколько заражённых в секунду может встать у одного игрока").defineInRange("spawnsPerSecond", 1, 0, 20);
        PLANETS_LANDING_SAFE = BUILDER.comment("Ближе этого к месту посадки первые минуты никто не встаёт (с 48 добегали и сразу убивали, 30.12)").defineInRange("landingSafe", 96.0, 0.0, 256.0);
        PLANETS_LANDING_SAFE_SECONDS = BUILDER.comment("Сколько секунд после посадки это действует; столько же заражённые не нападают на севшего, пока он сам никого не ударил").defineInRange("landingSafeSeconds", 120, 0, 3600);
        PLANETS_CALAMITY_WARNING = BUILDER.comment("За сколько секунд предупреждают о Бедствии").defineInRange("calamityWarning", 60, 0, 600);
        PLANETS_CALAMITY_MIN = BUILDER.comment("Бедствие встаёт не ближе этого, блоки").defineInRange("calamityMin", 80, 16, 256);
        PLANETS_CALAMITY_MAX = BUILDER.comment("И не дальше этого").defineInRange("calamityMax", 120, 16, 256);
        PLANETS_CALAMITY_NEAR = BUILDER.comment("Бедствие отстало, если до ближайшего игрока дальше этого, блоки").defineInRange("calamityNear", 48, 8, 256);
        PLANETS_CALAMITY_LOST = BUILDER.comment("Сколько секунд отставшее Бедствие ищет дорогу само, потом выходит к игрокам заново").defineInRange("calamityLost", 60, 5, 3600);
        PLANETS_CALAMITY_BACK_MIN = BUILDER.comment("Отставшее встаёт не ближе этого к игроку, блоки").defineInRange("calamityBackMin", 40, 8, 256);
        PLANETS_CALAMITY_BACK_MAX = BUILDER.comment("И не дальше этого").defineInRange("calamityBackMax", 64, 8, 256);
        PLANETS_HEARTH_POINTS = BUILDER.comment("Очки за выжженный очаг").defineInRange("hearthPoints", 75.0, 0.0, 100000.0);
        PLANETS_HEARTH_GUARD = BUILDER.comment("Сколько заражённых охраняют очаг").defineInRange("hearthGuard", 8, 0, 64);
        PLANETS_FIRST_HEARTH_MIN = BUILDER.comment("Первый очаг — не ближе этого к первой посадке").defineInRange("firstHearthMin", 150, 32, 1000);
        PLANETS_FIRST_HEARTH_MAX = BUILDER.comment("И не дальше этого").defineInRange("firstHearthMax", 250, 32, 1000);
        PLANETS_AIR_POINTS = BUILDER.comment("Очки за станцию, которой вернули воздух").defineInRange("airPoints", 150.0, 0.0, 100000.0);
        PLANETS_AIR_MAX = BUILDER.comment("Сколько станций на планете дают очки").defineInRange("airMax", 10, 0, 1000);
        PLANETS_AIR_SECONDS = BUILDER.comment("Сколько секунд подряд воздух должен держаться").defineInRange("airSeconds", 300, 1, 3600);
        PLANETS_AIR_BLOCKS = BUILDER.comment("Воздух нужен в точке очага и ещё в стольких пустых блоках вокруг").defineInRange("airBlocks", 40, 0, 1000);
        PLANETS_AIR_QUIET = BUILDER.comment("Ближе этого к живой станции заражённые не появляются").defineInRange("airQuiet", 32.0, 0.0, 256.0);
        PLANETS_RETURN_SECONDS = BUILDER.comment("/viva return: сколько секунд стоять на месте").defineInRange("returnSeconds", 15, 1, 600);
        PLANETS_FUEL_RESERVE = BUILDER.comment("Ракета: топлива меньше, чем туда и обратно, умноженное на это, — предупреждение").defineInRange("fuelReserve", 1.1, 0.0, 10.0);
        PLANETS_SUIT_DURABILITY = BUILDER.comment("Во сколько раз дольше служат скафандры Northstar: износ каждой части делится на это число; 1 — как в самом моде").defineInRange("suitDurability", 4.0, 1.0, 100.0);
        PLANETS_SUIT_OXYGEN = BUILDER.comment("Ракета: кислорода в скафандре меньше стольких секунд — предупреждение").defineInRange("suitOxygen", 1200, 0, 100000);
        PLANETS_POINTS = BUILDER.comment("Очки за убитых: «очки=моб|моб»; без мода — spore. Кого нет в списке, за того ноль").defineListAllowEmpty("points",
                java.util.List.of("1=inf_human|inf_husk|inf_villager|inf_diseased_villager|inf_wanderer|inf_witch|inf_pillager|inf_player|inf_drowned|inf_hazmat|bairn|spitter|plagued|braiomil|scamper|scavenger|saugling|mephitic|conductor",
                        "3=knight|slasher|leaper|griefer|howler|inf_vindicator|inf_evoker|lacerator|inebriater|chemist|volatile|gargoyle|busser|jagd|naiad|bloater|thorn|nuclea",
                        "10=biobloob|gorgon|protector|stalker|inquisitor|inf_contruct|hollen|brute|specter|gastgaber|brot|wendigo|grober",
                        "20=hvindicator|reaper|hevoker|ogre|vanguard",
                        "300=stahl|hohlfresser",
                        "350=sieger|verfall",
                        "400=gazenbreacher|hindenburg|kraken|leviathan",
                        "500=howitzer",
                        "2000=proto"), () -> "", o -> o instanceof String);
        PLANETS_OPEN = BUILDER.comment("Куда пускать ракеты: измерения Northstar. К остальным ракета не начнёт отсчёт, даже если всё ближнее очищено. Домой можно всегда")
                .defineListAllowEmpty("open", java.util.List.of("northstar:moon"), () -> "northstar:mars", o -> o instanceof String s && net.minecraft.resources.ResourceLocation.tryParse(s) != null);
        BUILDER.push("breaker");
        BREAKER_ENABLED = BUILDER.comment("Планетарный уничтожитель (заметка 04). Выключен, пока не проверен в игре: не ставится и не запускается").define("enabled", false);
        BREAKER_STRIKE = BUILDER.comment("Сколько процентов исходной цели планеты снимает один удар").defineInRange("strike", 15.0, 0.1, 100.0);
        BREAKER_LIMIT = BUILDER.comment("Больше стольких процентов удары на одной планете не снимут: остаток чистят руками").defineInRange("limit", 60.0, 0.0, 100.0);
        BREAKER_SECONDS = BUILDER.comment("Отсчёт до удара, секунды").defineInRange("seconds", 60, 5, 3600);
        BREAKER_RADIUS = BUILDER.comment("Радиус кратера, блоки. Больше — дольше тик сервера").defineInRange("radius", 10, 1, 24);
        BREAKER_DEPTH = BUILDER.comment("Глубина кратера, блоки").defineInRange("depth", 6, 1, 24);
        BREAKER_CLEAR = BUILDER.comment("Ближе этого не должно быть построек, станций и ракет, иначе запуск откажет").defineInRange("clear", 16, 1, 48);
        BUILDER.pop();
        PLANETS_NO_SCORE = BUILDER.comment("Погиб от такого урона — очков нет: иначе планету очистит яма без людей").defineListAllowEmpty("noScoreDamage",
                java.util.List.of("minecraft:freeze",
                        "minecraft:drown",
                        "minecraft:fall",
                        "minecraft:in_wall",
                        "minecraft:cramming",
                        "minecraft:starve",
                        "minecraft:out_of_world",
                        "minecraft:outside_border",
                        "minecraft:generic_kill",
                        "minecraft:generic",
                        "minecraft:dry_out",
                        "northstar:suffocation_no_oxygen",
                        "northstar:suffocation_no_spacesuit"), () -> "", o -> o instanceof String);
        PLANETS_RETURN_FROM = BUILDER.comment("/viva return работает в измерениях этих модов").defineListAllowEmpty("returnFrom",
                java.util.List.of("northstar"), () -> "", o -> o instanceof String);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private VivaConfig() {}

    /**
     * Значение конфига или запасное, если серверный конфиг ещё не загружен
     * (команды регистрируются раньше загрузки серверного конфига).
     */
    public static int getOr(ModConfigSpec.IntValue value, Supplier<Integer> fallback) {
        return SPEC.isLoaded() ? value.get() : fallback.get();
    }

    public static int homeMaxMembers() {
        return getOr(HOME_MAX_MEMBERS, HOME_MAX_MEMBERS::getDefault);
    }

    public static int homeCommandPermission() {
        return getOr(HOME_COMMAND_PERMISSION, HOME_COMMAND_PERMISSION::getDefault);
    }

    public static boolean wheelsEnabled() {
        return SPEC.isLoaded() ? WHEELS_ENABLED.get() : WHEELS_ENABLED.getDefault();
    }

    public static int wheelsMaxPerNetwork() {
        return getOr(WHEELS_MAX_PER_NETWORK, WHEELS_MAX_PER_NETWORK::getDefault);
    }

    public static int wheelsCheckInterval() {
        return getOr(WHEELS_CHECK_INTERVAL, WHEELS_CHECK_INTERVAL::getDefault);
    }

    public static int zhivaPhraseCooldownSeconds() {
        return getOr(ZHIVA_PHRASE_COOLDOWN, ZHIVA_PHRASE_COOLDOWN::getDefault);
    }

    public static int zhivaLowHealthPercent() {
        return getOr(ZHIVA_LOW_HEALTH_PERCENT, ZHIVA_LOW_HEALTH_PERCENT::getDefault);
    }

    public static int zhivaHealthCheckTicks() {
        return getOr(ZHIVA_HEALTH_CHECK_TICKS, ZHIVA_HEALTH_CHECK_TICKS::getDefault);
    }

    // тактика армии (номера в «09 Тесты» нет — TacticsGameTests)
    public static boolean perceptionEnabled() { return SPEC.isLoaded() ? percOn.get() : percOn.getDefault(); }
    public static double perceptionVehicleRange() { return d(percVehicle); }
    public static double perceptionAirRange() { return d(percAir); }
    public static double perceptionLoudRange() { return d(percLoud); }
    public static double perceptionShipSpeed() { return d(percShipSpeed); }
    public static int perceptionMarkTicks() { return i(percMark); }
    public static int perceptionNoticeSeconds() { return i(percNotice); }
    public static boolean infectionAntiAir() { return SPEC.isLoaded() ? infAntiAir.get() : infAntiAir.getDefault(); }
    public static double infectionRange() { return d(infRange); }
    public static int infectionCooldown() { return i(infCooldown); }
    public static int infectionShooters() { return i(infShooters); }
    public static boolean reachEnabled() { return SPEC.isLoaded() ? reachOn.get() : reachOn.getDefault(); }
    public static int reachDelay() { return i(reachDelay); }
    public static int reachCooldown() { return i(reachCooldown); }
    public static double reachRange() { return d(reachRange); }
    public static double reachSpeed() { return d(reachSpeed); }
    public static double reachBossDamage() { return d(reachDamage); }
    public static double swarmAirChase() { return d(swarmChase[0]); }
    public static double infectionDamage() { return d(infDamage); }
    public static double infectionSpeed() { return d(infSpeed); }
    public static double infectionTurn() { return d(infTurn); }
    public static double infectionSporeAlert() { return d(infSporeAlert); }
    public static double infectionFollowBonus() { return d(infFollow); }
    public static boolean tacticsFarAggro() { return SPEC.isLoaded() ? farAggro.get() : farAggro.getDefault(); }
    public static double tacticsFarAggroRange() { return d(farAggroRange); }
    public static java.util.List<? extends String> tacticsBreachMachines() { return c(breachMachines); }
    public static double tacticsSiegeRetreat() { return d(siegeRetreat); }
    public static int tacticsSiegeDrop() { return i(siegeDrop); }
    public static double spotterHover() { return d(spotHover); }
    public static double spotterSpeed() { return d(spotSpeed); }
    public static double spotterShare() { return d(spotShare); }
    public static double spotterAcquire() { return d(spotAcquire); }
    public static double spotterLose() { return d(spotLose); }
    public static int spotterMarkTicks() { return i(spotMarkTicks); }
    public static double seismicRadius() { return d(seisRadius); }
    public static double seismicShare() { return d(seisShare); }
    public static boolean seismicDeploy() { return SPEC.isLoaded() ? seismicDeploy.get() : seismicDeploy.getDefault(); }
    public static int seismicCooldown() { return i(seisCooldown); }
    public static double seismicSpacing() { return d(seisSpacing); }
    public static double testDistance() { return d(testDistance); }
    public static java.util.List<? extends String> testSquad() { return c(testSquad); }
    public static boolean testSpotter() { return SPEC.isLoaded() ? testSpotter.get() : testSpotter.getDefault(); }
    public static int testMarkSeconds() { return i(testMarkSeconds); }
    public static double gunshipCruise() { return d(gunCruise); }
    public static int gunshipMissileCooldown() { return i(gunMissileCooldown); }
    public static int gunshipMissileCount() { return i(gunMissileCount); }
    public static int gunshipMissileLifetime() { return i(gunMissileLifetime); }
    public static double gunshipMissileDamage() { return d(gunMissileDamage); }
    public static double gunshipMissilePower() { return d(gunMissilePower); }
    public static double gunshipMissileSpeed() { return d(gunMissileSpeed); }
    public static double gunshipMissileTurn() { return d(gunMissileTurn); }
    public static double gunshipMissileRange() { return d(gunMissileRange); }
    public static int gunshipRunCooldown() { return i(gunRunCooldown); }
    public static int gunshipBombs() { return i(gunBombs); }
    public static int gunshipBombGap() { return i(gunBombGap); }
    public static int gunshipBombFuse() { return i(gunBombFuse); }
    public static double gunshipBombPower() { return d(gunBombPower); }
    public static double gunshipRunHeight() { return d(gunRunHeight); }
    public static double gunshipRunLength() { return d(gunRunLength); }
    public static int gunshipShaftInterval() { return i(gunShaftInterval); }
    public static double gunshipShipPadding() { return d(gunShipPadding); }
    public static double gunshipBossBar() { return d(gunBossBar); }

    public static boolean tacticsFlank() { return SPEC.isLoaded() ? tacB[0].get() : tacB[0].getDefault(); }
    public static double guardianSlamRange() { return d(guardD[0]); }
    public static double guardianSlamRadius() { return d(guardD[1]); }
    public static double guardianSlamDamage() { return d(guardD[2]); }
    public static double guardianSlamKnockback() { return d(guardD[3]); }
    public static double guardianShellPower() { return d(guardD[4]); }
    public static double guardianMissileDamage() { return d(guardD[5]); }
    public static double guardianLeash() { return d(guardD[6]); }
    public static double guardianPhase2() { return d(guardD[7]); }
    public static double guardianPhase3() { return d(guardD[8]); }
    public static double guardianCallRange() { return d(guardD[9]); }
    public static int guardianSlamWindup() { return i(guardI[0]); }
    public static int guardianSlamCooldown() { return i(guardI[1]); }
    public static int guardianMissileCooldown() { return i(guardI[2]); }
    public static int guardianMissileLifetime() { return i(guardI[3]); }
    public static double tacticsFlankStandoff() { return d(tacD[0]); }
    public static double tacticsFlankSpacing() { return d(tacD[1]); }
    public static boolean tacticsSuppression() { return SPEC.isLoaded() ? tacB[1].get() : tacB[1].getDefault(); }
    public static int tacticsSuppressTicks() { return i(tacI[0]); }
    public static boolean tacticsRetreat() { return SPEC.isLoaded() ? tacB[2].get() : tacB[2].getDefault(); }
    public static double tacticsRetreatHealth() { return d(tacD[2]); }
    public static double tacticsRepairUntil() { return d(tacD[3]); }
    public static double tacticsRepairPerSecond() { return d(tacD[4]); }
    public static int tacticsRepairDelay() { return i(tacI[1]); }
    public static double tacticsRetreatDistance() { return d(tacD[5]); }
    public static double tacticsCallAlarm() { return d(tacD[6]); }
    public static boolean tacticsEmp() { return SPEC.isLoaded() ? tacB[3].get() : tacB[3].getDefault(); }
    public static double tacticsEmpRange() { return d(tacD[7]); }
    public static int tacticsEmpCooldown() { return i(tacI[2]); }
    public static int tacticsEmpJamTicks() { return i(tacI[3]); }
    public static boolean tacticsEmpSlowFalling() { return SPEC.isLoaded() ? tacB[4].get() : tacB[4].getDefault(); }
    public static int tacticsBreachDelay() { return i(tacI[4]); }
    public static int tacticsBreachFuse() { return i(tacI[5]); }
    public static int tacticsBreachCooldown() { return i(tacI[6]); }
    public static double tacticsBreachRange() { return d(tacD[9]); }
    public static double tacticsBreachPower() { return d(tacD[10]); }
    public static boolean tacticsDoctrine() { return SPEC.isLoaded() ? tacB[5].get() : tacB[5].getDefault(); }
    public static int tacticsDoctrineMinHits() { return i(tacI[7]); }
    public static double tacticsDoctrineShare() { return d(tacD[11]); }
    public static int tacticsDoctrineHalfLife() { return i(tacI[8]); }
    public static double tacticsMeleeDistance() { return d(tacD[12]); }
    public static double tacticsKiteDistance() { return d(tacD[13]); }
    public static int tacticsStrafeTicks() { return i(tacI[9]); }
    public static double tacticsSpreadFactor() { return d(tacD[14]); }
    public static double tacticsStrafeStep() { return d(tacD[15]); }

    // мех-титан (номера в «09 Тесты» нет — TitanGameTests)
    public static int titanBeamChargeTicks() { return i(titanI[0]); }
    public static int titanBeamFireTicks() { return i(titanI[1]); }
    public static int titanBeamCooldown() { return i(titanI[2]); }
    public static int titanBeamHitInterval() { return i(titanI[3]); }
    public static double titanBeamDamage() { return d(titanD[0]); }
    public static double titanBeamPlayerShare() { return d(titanPlayerShare); }
    public static double titanBeamRadius() { return d(titanD[1]); }
    public static double titanBeamRange() { return d(titanD[2]); }
    public static double titanBeamOvershoot() { return d(titanD[3]); }
    public static int titanMissileCount() { return i(titanI[4]); }
    public static int titanMissileInterval() { return i(titanI[5]); }
    public static int titanMissileCooldown() { return i(titanI[6]); }
    public static int titanMissileLifetime() { return i(titanI[7]); }
    public static int titanMissileHomingDelay() { return i(titanI[10]); }
    public static double titanMissileDamage() { return d(titanD[4]); }
    public static double titanMissilePower() { return d(titanD[5]); }
    public static double titanMissileSpeed() { return d(titanD[6]); }
    public static double titanMissileTurn() { return d(titanD[7]); }
    public static double titanMissileRange() { return d(titanD[18]); }
    public static int titanStompWindup() { return i(titanI[8]); }
    public static int titanStompCooldown() { return i(titanI[9]); }
    public static double titanStompTrigger() { return d(titanD[8]); }
    public static double titanStompRadius() { return d(titanD[9]); }
    public static double titanStompDamage() { return d(titanD[10]); }
    public static double titanStompKnockback() { return d(titanD[11]); }
    public static double titanFlyingHeight() { return d(titanD[12]); }
    public static double titanGunRange() { return d(titanD[17]); }
    public static double titanSoundVolume() { return d(titanD[13]); }
    public static double titanStepHeight() { return d(titanD[14]); }
    public static double titanCrushHardness() { return d(titanD[19]); }
    public static int titanCrushPerTick() { return i(titanI[11]); }
    public static double titanPursuitRange() { return d(titanD[15]); }
    public static double titanBossBarRange() { return d(titanD[16]); }

    private static double d(ModConfigSpec.DoubleValue v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    private static int i(ModConfigSpec.IntValue v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    public static boolean armyEnabled() {
        return SPEC.isLoaded() ? ARMY_ENABLED.get() : ARMY_ENABLED.getDefault();
    }

    public static int armyPatrolRadius() { return i(ARMY_PATROL_RADIUS); }
    public static int armyPatrolHeight() { return i(ARMY_PATROL_HEIGHT); }
    public static int armySectorSize() { return i(ARMY_SECTOR_SIZE); }
    public static double armySightRange() { return d(ARMY_SIGHT_RANGE); }
    public static double armyAlarmPerSight() { return d(ARMY_ALARM_PER_SIGHT); }
    public static double armyAlarmPerKill() { return d(ARMY_ALARM_PER_KILL); }
    public static double armyAlarmDecay() { return d(ARMY_ALARM_DECAY); }
    public static int armyWaveThreshold() { return i(ARMY_WAVE_THRESHOLD); }
    public static int armyWaveDelay() { return i(ARMY_WAVE_DELAY); }
    public static int armyWaveWarning() { return i(ARMY_WAVE_WARNING); }
    public static double armyWaveDistance() { return d(ARMY_WAVE_DISTANCE); }
    public static int armyMaxMachines() { return i(ARMY_MAX_MACHINES); }
    public static int armyMaxHeavy() { return i(ARMY_MAX_HEAVY); }
    public static double armyHeavyGroupRadius() { return d(ARMY_HEAVY_GROUP_RADIUS); }
    public static int armyHeavyDespawn() { return i(ARMY_HEAVY_DESPAWN); }

    public static java.util.List<? extends String> armyWave(int level) {
        var v = ARMY_WAVES[Math.max(1, Math.min(4, level))];
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    private static final List<String> COIN_STAGES = List.of("numismatics:creative_vendor=rozhdenie", "numismatics:spur=rozhdenie", "numismatics:bevel=rozhdenie",
            "numismatics:sprocket=rozhdenie", "numismatics:cog=rozhdenie", "numismatics:crown=rozhdenie", "numismatics:sun=rozhdenie");

    /** Дописать строки, ключа которых (до первого «=») в списке нет. @return что-то дописано */
    private static boolean appendMissing(ModConfigSpec.ConfigValue<java.util.List<? extends String>> value, List<String> lines) {
        List<String> next = new java.util.ArrayList<>(value.get());
        boolean added = false;
        for (String line : lines) {
            String key = line.substring(0, line.indexOf('=') + 1);
            if (next.stream().noneMatch(x -> x.startsWith(key))) {
                next.add(line);
                added = true;
            }
        }
        if (added) value.set(next);
        return added;
    }

    /** Заменить строку на новую, только если она точно прежняя. */
    private static void swap(ModConfigSpec.ConfigValue<java.util.List<? extends String>> value, String old, String now) {
        List<String> next = new java.util.ArrayList<>(value.get());
        if (java.util.Collections.replaceAll(next, old, now)) value.set(next);
    }

    /** Дописать строку key + rest после последней строки с началом group. Группы нет (список переписан) или такая строка уже есть — не трогаем. */
    private static void insert(ModConfigSpec.ConfigValue<java.util.List<? extends String>> value, String group, String key, String rest) {
        List<String> next = new java.util.ArrayList<>(value.get());
        int at = -1;
        for (int n = 0; n < next.size(); n++) {
            if (next.get(n).startsWith(key)) return;
            if (next.get(n).startsWith(group)) at = n;
        }
        if (at < 0) return;
        next.add(at + 1, key + rest);
        value.set(next);
    }

    /** Строки gift_* из списка по умолчанию — после последнего заказа их стадии. Нет заказов этой стадии (список свой) — не дописываем. */
    private static void addGifts() {
        List<String> next = new java.util.ArrayList<>(ORDERS_POOL.get());
        for (String line : ORDERS_POOL.getDefault()) {
            if (!line.startsWith("gift_")) continue;
            String[] g = line.split("\\|");
            int at = -1;
            boolean have = false;
            for (int n = 0; n < next.size(); n++) {
                String[] x = next.get(n).split("\\|");
                have |= x[0].trim().equals(g[0]);
                if (x.length > 2 && x[2].trim().equals(g[2])) at = n;
            }
            if (!have && at >= 0) next.add(at + 1, line);
        }
        ORDERS_POOL.set(next);
    }

    private static boolean same(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    /**
     * Разовый перенос сохранённых конфигов (16.12): у стража ядра раньше не было оружия — дальность, урон и скорость 0;
     * титан был медленнее (0,14) и луч бил на 10; лаборатория и Нексус стояли в 10 000 блоков. Если в файле эти старые
     * значения — ставим новые по умолчанию.
     * Номера в «09 Тесты» нет — GuardianGameTests.oldConfigMigrated.
     * @return что-то поменялось
     */
    public static boolean migrate() {
        return migrate(true);
    }

    /** Для тестов в других пакетах: перенос без записи в файл. */
    public static boolean migrateForTests() {
        return migrate(false);
    }

    /** @param save записать в файл (тесты — false, чтобы их значения не остались в конфиге) */
    static boolean migrate(boolean save) {
        boolean changed = false;
        Machine g = MACHINES.get(dev.rezus.vivacore.army.MachineType.CORE_GUARDIAN);
        if (g.fireRange().get() == 0 && g.damage().get() == 0) {
            for (ModConfigSpec.DoubleValue v : java.util.List.of(g.speed(), g.fireRange(), g.detectRange(), g.damage(), g.spread(), g.projectileSpeed())) {
                v.set(v.getDefault());
            }
            for (ModConfigSpec.IntValue v : java.util.List.of(g.cooldown(), g.burst(), g.burstGap())) v.set(v.getDefault());
            changed = true;
        }
        // у дрона-разведчика раньше не было оружия (Н6, 23.12)
        Machine drone = MACHINES.get(dev.rezus.vivacore.army.MachineType.SCOUT_DRONE);
        if (drone.damage().get() == 0 && drone.projectileSpeed().get() == 1) {
            for (ModConfigSpec.DoubleValue v : java.util.List.of(drone.damage(), drone.spread(), drone.projectileSpeed())) v.set(v.getDefault());
            for (ModConfigSpec.IntValue v : java.util.List.of(drone.cooldown(), drone.burst(), drone.burstGap())) v.set(v.getDefault());
            changed = true;
        }
        if (!WHEELS_OFF_ONCE.get()) {
            // один раз: прежнее «включено» было значением по умолчанию; включат снова руками — останется включено
            WHEELS_ENABLED.set(false);
            WHEELS_OFF_ONCE.set(true);
            changed = true;
        }
        Machine titan = MACHINES.get(dev.rezus.vivacore.army.MachineType.MECH_TITAN);
        if (Math.abs(titan.speed().get() - 0.14) < 1e-9) {
            titan.speed().set(titan.speed().getDefault());
            changed = true;
        }
        if (Math.abs(titanD[0].get() - 10.0) < 1e-9) {
            titanD[0].set(titanD[0].getDefault());
            changed = true;
        }
        // лаборатория (фабрика) и Нексус — с 10 000 на 30 000 блоков от спавна (решение Батыра 16.12)
        if (Math.abs(STRUCTURES_DISTANCE.get() - 10000.0) < 1e-9) {
            STRUCTURES_DISTANCE.set(STRUCTURES_DISTANCE.getDefault());
            changed = true;
        }
        // зоны влияния под постройки на 30 000: все расстояния ×3,1 (решение Батыра 17.12, задача 21).
        // Каждое число — только если в файле старое значение по умолчанию: правку Батыра руками не трогаем
        if (same(ZONES_RADIUS.get(), 9500.0)) { ZONES_RADIUS.set(ZONES_RADIUS.getDefault()); changed = true; }
        if (same(ZONES_DROP_PER_1000.get(), 0.1)) { ZONES_DROP_PER_1000.set(ZONES_DROP_PER_1000.getDefault()); changed = true; }
        if (same(ZONES_CORE_RADIUS.get(), 1000.0)) { ZONES_CORE_RADIUS.set(ZONES_CORE_RADIUS.getDefault()); changed = true; }
        if (LAB_COMPOSITION_OLD.equals(List.copyOf(ZONES_LAB_COMPOSITION.get()))) {
            ZONES_LAB_COMPOSITION.set(LAB_COMPOSITION_DEFAULT);
            changed = true;
        }
        // моды уюта 17.12 (задача 22): в сохранённом списке itemStages их строк нет — дописать, если ни одной нет
        List<String> cozy = List.of("vinery=pervye_shagi", "herbalbrews=pervye_shagi", "pantry=pervye_shagi", "mcwholidays=pervye_shagi",
                "fairylights=pervye_shagi", "snowyspirit=pervye_shagi", "winteroverhaul=pervye_shagi", "jackpot=pervye_shagi");
        List<? extends String> stages = KNOWLEDGE_ITEM_STAGES.get();
        if (stages.stream().noneMatch(s -> cozy.stream().anyMatch(c -> s.startsWith(c.substring(0, c.indexOf('=') + 1))))) {
            List<String> next = new java.util.ArrayList<>(stages);
            next.addAll(cozy);
            KNOWLEDGE_ITEM_STAGES.set(next);
            changed = true;
        }
        // задача 22, п. 5 (метка — строка iceandfire): новые моды в itemStages, маски руд и измерения
        if (KNOWLEDGE_ITEM_STAGES.get().stream().noneMatch(x -> x.startsWith("iceandfire="))) {
            changed |= appendMissing(KNOWLEDGE_ITEM_STAGES, MODS_22_5_STAGES);
            changed |= appendMissing(KNOWLEDGE_ORE_MASKS, MODS_22_5_ORE_MASKS);
            changed |= appendMissing(KNOWLEDGE_DIMENSION_STAGES, MODS_22_5_DIMENSIONS);
        }
        // задача 23: монеты и автомат магазина — со стадии 1
        changed |= appendMissing(KNOWLEDGE_ITEM_STAGES, COIN_STAGES);
        // задача 24: Drawn Magic — стадия 2
        changed |= appendMissing(KNOWLEDGE_ITEM_STAGES, List.of("glyphcast=pervye_shagi"));
        if (!DESIGN_A_ONCE.get()) {
            // один раз (20.12): числа под знания Г1, часть А, и «Пуск» вместе со знаниями. Каждое — только если в файле прежнее
            // значение по умолчанию; вернут его руками после переноса — останется
            changed = true;
            DESIGN_A_ONCE.set(true);
            if (List.of(60, 60, 60, 60, 60).equals(List.copyOf(KNOWLEDGE_TRIAL_PERCENT.get()))) KNOWLEDGE_TRIAL_PERCENT.set(KNOWLEDGE_TRIAL_PERCENT.getDefault());
            if (CYBER_KNOWLEDGE_TENTHS.get() == 3) CYBER_KNOWLEDGE_TENTHS.set(CYBER_KNOWLEDGE_TENTHS.getDefault());
            if (BOND_POINTS_PER_KNOWLEDGE.get() == 1) BOND_POINTS_PER_KNOWLEDGE.set(BOND_POINTS_PER_KNOWLEDGE.getDefault());
            if (STORY_TABLE_OLD.equals(List.copyOf(STORY_TABLE.get()))) STORY_TABLE.set(STORY_TABLE_DEFAULT);
            if (PROJECT_MODE.get() == dev.rezus.vivacore.project.Project.Mode.STAGE) PROJECT_MODE.set(PROJECT_MODE.getDefault());
            appendMissing(KNOWLEDGE_ITEM_STAGES, List.of("ntgl=ponimanie"));
        }
        if (!DESIGN_B_ONCE.get()) {
            // один раз (21.12): пороги стадии 4 под Г2 и баланс, принятый Батыром. Списки — по строке: своя строка Батыра остаётся
            changed = true;
            DESIGN_B_ONCE.set(true);
            if (STORY_TABLE_A.equals(List.copyOf(STORY_TABLE.get()))) STORY_TABLE.set(STORY_TABLE_DEFAULT);
            if (List.of(0, 5, 15, 30, 50).equals(List.copyOf(CYBER_STAGE_BONUS.get()))) CYBER_STAGE_BONUS.set(CYBER_STAGE_BONUS.getDefault());
            if (List.of(5, 15, 35, 70, 120, 200).equals(List.copyOf(BOND_LEVELS.get()))) BOND_LEVELS.set(BOND_LEVELS.getDefault());
            if (List.of(24, 40, 64, 110, 160).equals(List.copyOf(ORDERS_DAILY_COINS.get()))) ORDERS_DAILY_COINS.set(ORDERS_DAILY_COINS.getDefault());
            if (VILLAGE_MAGIC_ORDERS.get() == 10) VILLAGE_MAGIC_ORDERS.set(VILLAGE_MAGIC_ORDERS.getDefault());
            swap(ORDERS_POOL, "flour|bring|3|create:wheat_flour|16|20", "flour|bring|3|create:wheat_flour|32|20");
            swap(ORDERS_POOL, "shafts|bring|3|create:shaft|32|18", "shafts|bring|3|create:shaft|64|18");
            swap(PROJECT_NEEDS, "foundation|create:andesite_alloy|1024", "foundation|create:andesite_alloy|512");
            swap(PROJECT_NEEDS, "navigation|create_radar:radar_dish_block|16", "navigation|create_radar:radar_dish_block|8");
            insert(PROJECT_NEEDS, "foundation|", "foundation|create:sturdy_sheet|", "64");
            insert(PROJECT_NEEDS, "engine|", "engine|aeronautics:levitite|", "32");
            insert(SHOP_ENTRIES, "sell|", "sell|create:brass_ingot|", "16|24|2");
            insert(SHOP_ENTRIES, "sell|", "sell|minecraft:ender_pearl|", "4|16|2");
            insert(SHOP_ENTRIES, "sell|", "sell|rubberworks:rubber|", "16|8|4");
        }
        if (!GIFTS_ONCE.get()) {
            // один раз (21.12): заказы-подарки. Потом уберут строку руками — не вернётся
            changed = true;
            GIFTS_ONCE.set(true);
            addGifts();
        }
        if (!KNOWLEDGE_NATURAL_ITEMS.get().contains(MODS_22_5_NATURAL.get(0))) {
            List<String> shots = new java.util.ArrayList<>(SHIELD_HOSTILE_PROJECTILES.get());
            for (String i : IAF_CHARGES) if (!shots.contains(i)) shots.add(i);
            SHIELD_HOSTILE_PROJECTILES.set(shots);
            List<String> nat = new java.util.ArrayList<>(KNOWLEDGE_NATURAL_ITEMS.get());
            for (String i : MODS_22_5_NATURAL) if (!nat.contains(i)) nat.add(i);
            KNOWLEDGE_NATURAL_ITEMS.set(nat);
            changed = true;
        }
        if (!BALANCE_C_ONCE.get()) {
            // один раз (22.12, заметка 26, баланс геймдизайнера): 64 стержня Всполоха в проекте вместо 128 (сразу за испытанием
            // на 20 — одна и та же ферма), «Друг» от 70 вместо 60 (60 при старте 50 — первый же вечер). Только прежние значения
            changed = true;
            BALANCE_C_ONCE.set(true);
            swap(PROJECT_NEEDS, "engine|minecraft:blaze_rod|128", "engine|minecraft:blaze_rod|64");
            if (List.of(60, 30, 15, 5).equals(List.copyOf(REPUTATION_LEVELS.get()))) REPUTATION_LEVELS.set(REPUTATION_LEVELS.getDefault());
        }
        if (!PART_B_ONCE.get()) {
            // один раз (22.12, часть Б): доли испытания и пороги событий считаются от умений — только вместе со счётом. Свои числа Батыра остаются
            changed = true;
            PART_B_ONCE.set(true);
            if (List.of(80, 50, 60, 60, 60).equals(List.copyOf(KNOWLEDGE_TRIAL_PERCENT.get()))) KNOWLEDGE_TRIAL_PERCENT.set(KNOWLEDGE_TRIAL_PERCENT.getDefault());
            if (STORY_TABLE_B.equals(List.copyOf(STORY_TABLE.get()))) STORY_TABLE.set(STORY_TABLE_DEFAULT);
        }
        if (!STORY_C_ONCE.get()) {
            // один раз (22.12, проверка геймдизайнера): знание ждёт родителя в цепочке, доля умений растёт медленнее — пороги стадии 4 ниже.
            // Отдельно от partBOnce: он в готовых конфигах уже мог сработать. Своя таблица Батыра остаётся
            changed = true;
            STORY_C_ONCE.set(true);
            if (STORY_TABLE_C.equals(List.copyOf(STORY_TABLE.get()))) STORY_TABLE.set(STORY_TABLE_DEFAULT);
        }
        if (!LAUNCH_ONCE.get()) {
            // один раз (23.12): 35 заказов стадий 2–5, повтор Джаузы, детали машин и желанные покупки в лавке. Строки с тем же id или предметом не трогаем
            changed = true;
            LAUNCH_ONCE.set(true);
            List<String> pool = new java.util.ArrayList<>(ORDERS_POOL.get());
            for (String line : ORDERS_POOL.getDefault()) {
                String id = line.substring(0, line.indexOf('|') + 1);
                if (!line.contains("|place|") && pool.stream().noneMatch(x -> x.startsWith(id))) pool.add(line);
            }
            ORDERS_POOL.set(pool);
            STORY_TABLE.set(STORY_TABLE.get().stream().map(x -> x.equals("4|55|boss:mech_titan|") ? TITAN_AGAIN : x).toList());
            for (String line : SHOP_ENTRIES.getDefault()) {
                int cut = line.indexOf('|', 5) + 1;
                if (!line.startsWith("sell|vivacore:") && !LAUNCH_GOODS.contains(line.substring(0, cut))) continue;
                insert(SHOP_ENTRIES, "sell|vivacore:", line.substring(0, cut), line.substring(cut));
            }
        }
        if (!NUKE_LAST_ONCE.get()) {
            // один раз (30.12, решение Батыра): удар — последнее в финале обороны, а по порогу стадии 5 он приходил сразу после «Пуска».
            // Убираем и из своей таблицы: остальные строки не трогаем. Команда оператора остаётся
            changed = true;
            NUKE_LAST_ONCE.set(true);
            STORY_TABLE.set(withoutNuke(STORY_TABLE.get()));
        }
        List<? extends String> bosses = BOSS_TYPES.get();
        if (bosses.stream().noneMatch(s -> s.startsWith("yeti="))) {
            // один раз (метка — yeti): Bosses'Rise и пропущенные старыми конфигами Джауза и вертолёт
            List<String> next = new java.util.ArrayList<>(bosses);
            for (String line : java.util.stream.Stream.concat(java.util.stream.Stream.of("mech_titan=vivacore:mech_titan|1",
                    "gunship=vivacore:gunship|1"), BOSSES_RISE.stream()).toList()) {
                String id = line.substring(0, line.indexOf('=') + 1);
                if (next.stream().noneMatch(x -> x.startsWith(id))) next.add(line);
            }
            BOSS_TYPES.set(next);
            changed = true;
        }
        List<? extends String> natural = KNOWLEDGE_NATURAL_ITEMS.get();
        if (!natural.contains("jackpot:root_of_all_evil")) {
            List<String> next = new java.util.ArrayList<>(natural);
            next.addAll(JACKPOT_VINERY_NATURAL);
            KNOWLEDGE_NATURAL_ITEMS.set(next);
            changed = true;
        }
        if (changed && save) SPEC.save();
        return changed;
    }

    /** Для теста: как будто конфиг ещё не переносили. */
    public static void wheelsMigrationForTests(boolean done) {
        WHEELS_OFF_ONCE.set(done);
    }

    /** То же для переноса под знания Г1, часть А. */
    public static void designMigrationForTests(boolean done) {
        DESIGN_A_ONCE.set(done);
    }

    /** То же для переноса под Г2 и баланс 21.12. */
    public static void designBMigrationForTests(boolean done) {
        DESIGN_B_ONCE.set(done);
    }

    /** То же для баланса 22.12. */
    public static void balanceCMigrationForTests(boolean done) {
        BALANCE_C_ONCE.set(done);
    }

    /** То же для видов знаний (часть Б). */
    public static void storyChainsMigrationForTests(boolean done) {
        STORY_C_ONCE.set(done);
    }

    /** То же для заказов стадий 2–5 и деталей в лавке. */
    /** Дорогие желанные покупки (23.12): на стадиях 3 и 5 шпоры копились, а тратить их было не на что. */
    private static final java.util.Set<String> LAUNCH_GOODS = java.util.Set.of("sell|minecraft:name_tag|", "sell|minecraft:experience_bottle|",
            "sell|minecraft:sponge|", "sell|minecraft:totem_of_undying|", "sell|minecraft:enchanted_golden_apple|");

    /** Таблица событий без ядерного удара: ни «первым разом», ни случайным. */
    static List<String> withoutNuke(List<? extends String> table) {
        List<String> out = new java.util.ArrayList<>();
        for (String line : table) {
            String[] p = line.split("\\|", -1);
            if (p.length < 3 || !line.contains("nuke")) {
                out.add(line);
                continue;
            }
            List<String> pool = p.length < 4 ? List.of() : java.util.Arrays.stream(p[3].split(",")).filter(x -> !x.isBlank() && !nuke(x)).toList();
            if (nuke(p[2]) && pool.isEmpty()) continue;
            String first = nuke(p[2]) ? pool.get(0).split("\\*")[0].trim() : p[2];
            out.add(p[0] + "|" + p[1] + "|" + first + "|" + String.join(",", pool));
        }
        return out;
    }

    private static boolean nuke(String spec) {
        return spec.trim().matches("nuke([:*].*)?");
    }

    public static void nukeMigrationForTests(boolean done) {
        NUKE_LAST_ONCE.set(done);
    }

    public static void launchMigrationForTests(boolean done) {
        LAUNCH_ONCE.set(done);
    }

    public static void partBMigrationForTests(boolean done) {
        PART_B_ONCE.set(done);
    }

    /** То же для заказов-подарков. */
    public static void giftsMigrationForTests(boolean done) {
        GIFTS_ONCE.set(done);
    }

    /** Загрузка серверного конфига — перенос старых значений. */
    public static void onConfigLoading(net.neoforged.fml.event.config.ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() != SPEC) return;
        if (migrate()) dev.rezus.vivacore.VivaCore.LOGGER.info("Viva Core: конфиг — старые значения заменены новыми (страж ядра, титан, расстояние до построек)");
    }

    public static double machineHealth(dev.rezus.vivacore.army.MachineType t) { return d(MACHINES.get(t).health()); }
    public static double machineScale(dev.rezus.vivacore.army.MachineType t) { return d(SIZES.get(t).scale()); }
    public static double machineHitboxWidth(dev.rezus.vivacore.army.MachineType t) { return d(SIZES.get(t).hitboxWidth()); }
    public static double machineHitboxHeight(dev.rezus.vivacore.army.MachineType t) { return d(SIZES.get(t).hitboxHeight()); }
    public static double machineSpeed(dev.rezus.vivacore.army.MachineType t) { return d(MACHINES.get(t).speed()); }
    public static double machineArmor(dev.rezus.vivacore.army.MachineType t) { return d(MACHINES.get(t).armor()); }
    public static double machineFireRange(dev.rezus.vivacore.army.MachineType t) { return d(MACHINES.get(t).fireRange()); }
    /** Для тестов: значение конфига дистанции огня. */
    public static ModConfigSpec.DoubleValue machineFireRangeValue(dev.rezus.vivacore.army.MachineType t) { return MACHINES.get(t).fireRange(); }
    public static double machineDetectRange(dev.rezus.vivacore.army.MachineType t) { return d(MACHINES.get(t).detectRange()); }
    public static double machineDamage(dev.rezus.vivacore.army.MachineType t) { return d(MACHINES.get(t).damage()); }
    /** Для тестов: значение конфига урона. */
    public static ModConfigSpec.DoubleValue machineDamageValue(dev.rezus.vivacore.army.MachineType t) { return MACHINES.get(t).damage(); }
    public static int machineCooldown(dev.rezus.vivacore.army.MachineType t) { return i(MACHINES.get(t).cooldown()); }
    public static int machineBurst(dev.rezus.vivacore.army.MachineType t) { return i(MACHINES.get(t).burst()); }
    public static int machineBurstGap(dev.rezus.vivacore.army.MachineType t) { return i(MACHINES.get(t).burstGap()); }
    public static double machineSpread(dev.rezus.vivacore.army.MachineType t) { return d(MACHINES.get(t).spread()); }
    public static double machineProjectileSpeed(dev.rezus.vivacore.army.MachineType t) { return d(MACHINES.get(t).projectileSpeed()); }
    public static double armyAlertRange() { return d(ARMY_ALERT_RANGE); }
    public static int armyGrudgeTicks() { return i(ARMY_GRUDGE_TICKS); }
    public static double heliCruiseHeight() { return d(HELI_CRUISE_HEIGHT); }
    public static double heliOrbitRadius() { return d(HELI_ORBIT_RADIUS); }
    public static double heliPatrolRadius() { return d(HELI_PATROL_RADIUS); }
    public static double heliAttackRange() { return d(HELI_ATTACK_RANGE); }
    public static double heliSearchRange() { return d(HELI_SEARCH_RANGE); }
    public static double heliClimbSpeed() { return d(HELI_CLIMB_SPEED); }
    public static double heliSpreadFactor() { return d(HELI_SPREAD_FACTOR); }
    public static double heliRunHeightFactor() { return d(HELI_RUN_HEIGHT_FACTOR); }
    public static int heliRunInterval() { return i(HELI_RUN_INTERVAL); }
    public static double heliRocketDamage() { return d(HELI_ROCKET_DAMAGE); }
    public static int heliRocketCooldown() { return i(HELI_ROCKET_COOLDOWN); }
    public static double heliRocketPower() { return d(HELI_ROCKET_POWER); }
    public static double heliRocketSpeed() { return d(HELI_ROCKET_SPEED); }
    public static double tankShellPower() { return d(TANK_SHELL_POWER); }
    public static double heavyFrontMultiplier() { return d(HEAVY_FRONT_MULTIPLIER); }
    public static double heavyShieldAngle() { return d(HEAVY_SHIELD_ANGLE); }
    public static int sniperLaserTicks() { return i(SNIPER_LASER_TICKS); }
    public static double swarmAuraRadius() { return d(SWARM_AURA_RADIUS); }
    public static int armyPierceBlocks() { return i(ARMY_PIERCE_BLOCKS); }
    public static boolean armyHitscanBullets() { return b(ARMY_HITSCAN_BULLETS); }
    public static int armyDirectDriveTicks() { return i(ARMY_DIRECT_DRIVE); }
    public static int armyShutdownSeconds() { return i(ARMY_SHUTDOWN_SECONDS); }
    public static double armyHitscanRangeFactor() { return d(ARMY_HITSCAN_RANGE_FACTOR); }
    public static double armyTracerSendRange() { return d(ARMY_TRACER_SEND_RANGE); }
    public static int armyMaxProjectilesPerSector() { return i(ARMY_MAX_PROJECTILES); }
    public static int armyMaxExplosionsPerTick() { return i(ARMY_MAX_EXPLOSIONS); }
    public static double armyInfectionChance() { return d(ARMY_INFECTION_CHANCE); }

    public static java.util.List<? extends String> armyTargets(boolean infected) {
        var v = infected ? ARMY_TARGETS_INFECTED : ARMY_TARGETS_ORION;
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    public static String orionAccessCode() {
        return SPEC.isLoaded() ? ORION_ACCESS_CODE.get() : ORION_ACCESS_CODE.getDefault();
    }

    public static double orionAttemptCooldownSeconds() {
        return d(ORION_ATTEMPT_COOLDOWN);
    }

    public static boolean orionGiveNote() {
        return SPEC.isLoaded() ? ORION_GIVE_NOTE.get() : ORION_GIVE_NOTE.getDefault();
    }

    public static double orionTerminalReach() {
        return d(ORION_TERMINAL_REACH);
    }

    public static int orionDoorSlideTicks() {
        return i(ORION_DOOR_SLIDE_TICKS);
    }

    public static boolean orionDoorSlidesDown() {
        return SPEC.isLoaded() ? ORION_DOOR_SLIDES_DOWN.get() : ORION_DOOR_SLIDES_DOWN.getDefault();
    }

    public static int emergencyLightLevel() {
        return i(ORION_EMERGENCY_LIGHT);
    }

    private static boolean b(ModConfigSpec.BooleanValue v) { return SPEC.isLoaded() ? v.get() : v.getDefault(); }
    private static <T> T c(ModConfigSpec.ConfigValue<T> v) { return SPEC.isLoaded() ? v.get() : v.getDefault(); }
    public static boolean structuresAutoPlace() { return b(STRUCTURES_AUTO_PLACE); }
    public static double structuresDistance() { return d(STRUCTURES_DISTANCE); }
    public static double structuresAngleShift() { return d(STRUCTURES_ANGLE_SHIFT); }
    public static double structuresAngleStep() { return d(STRUCTURES_ANGLE_STEP); }
    public static double structuresDistanceShift() { return d(STRUCTURES_DISTANCE_SHIFT); }
    public static double structuresDistanceStep() { return d(STRUCTURES_DISTANCE_STEP); }
    public static int structuresLandRadius() { return i(STRUCTURES_LAND_RADIUS); }
    public static int structuresFoundationDepth() { return i(STRUCTURES_FOUNDATION_DEPTH); }
    public static int structuresLandGrid() { return i(STRUCTURES_LAND_GRID); }
    public static double structuresIslandFactor() { return d(STRUCTURES_ISLAND_FACTOR); }
    public static int structuresCrashSearch() { return i(STRUCTURES_CRASH_SEARCH); }
    public static int structuresTreeMargin() { return i(STRUCTURES_TREE_MARGIN); }
    public static int structuresTreeHeight() { return i(STRUCTURES_TREE_HEIGHT); }
    public static int structuresEdgeBlend() { return i(STRUCTURES_EDGE_BLEND); }
    public static int structuresEdgeSlope() { return i(STRUCTURES_EDGE_SLOPE); }
    public static int structuresEdgeInner() { return i(STRUCTURES_EDGE_INNER); }
    public static String structuresFoundationBlock() { return c(STRUCTURES_FOUNDATION_BLOCK); }
    public static int structuresClearAbove() { return i(STRUCTURES_CLEAR_ABOVE); }
    public static int structuresPrepareDistance() { return i(STRUCTURES_PREPARE_DISTANCE); }
    public static boolean structuresCrashSpawnRadiusZero() { return b(STRUCTURES_CRASH_SPAWN_RADIUS_ZERO); }
    public static boolean garrisonEnabled() { return b(GARRISON_ENABLED); }
    public static java.util.List<? extends String> garrisonRoster() { return c(GARRISON_ROSTER); }
    public static int garrisonPerDay() { return i(GARRISON_PER_DAY); }
    public static double garrisonActivateRange() { return d(GARRISON_ACTIVATE); }
    public static double garrisonReleaseRange() { return Math.max(d(GARRISON_RELEASE), d(GARRISON_ACTIVATE) + 16); }
    public static int garrisonReleaseSeconds() { return i(GARRISON_RELEASE_SECONDS); }
    public static int garrisonAlarmDelay() { return i(GARRISON_ALARM_DELAY); }
    public static double garrisonHeliRadius() { return d(GARRISON_HELI_RADIUS); }
    public static int garrisonTankDistance() { return i(GARRISON_TANK_DISTANCE); }
    public static int garrisonInfantryDistance() { return i(GARRISON_INFANTRY_DISTANCE); }
    public static boolean garrisonRoad() { return b(GARRISON_ENABLED) && b(GARRISON_ROAD); }
    public static int garrisonRoadInterval() { return i(GARRISON_ROAD_INTERVAL); }
    public static double garrisonRoadChance() { return d(GARRISON_ROAD_CHANCE); }
    public static double garrisonDroneDistance() { return d(GARRISON_DRONE_DISTANCE); }
    public static double garrisonPatrolDistance() { return d(GARRISON_PATROL_DISTANCE); }
    public static java.util.List<? extends String> garrisonRoadDrones() { return c(GARRISON_ROAD_DRONES); }
    public static java.util.List<? extends String> garrisonRoadPatrol() { return c(GARRISON_ROAD_PATROL); }
    public static String structuresGuardianType() { return c(STRUCTURES_GUARDIAN); }
    public static java.util.List<? extends String> structuresGuardTypes() { return c(STRUCTURES_GUARDS); }
    public static boolean zonesEnabled() { return b(ZONES_ENABLED); }
    public static double zonesCoreRadius() { return d(ZONES_CORE_RADIUS); }
    public static double zonesRadius() { return d(ZONES_RADIUS); }
    public static double zonesDropPer1000() { return d(ZONES_DROP_PER_1000); }
    public static double zonesGuardChance() { return d(ZONES_GUARD_CHANCE); }
    public static int zonesFullStage() { return i(ZONES_FULL_STAGE); }
    public static java.util.List<? extends String> zonesLabComposition() { return c(ZONES_LAB_COMPOSITION); }
    public static int zhivaSpaceGapSeconds() { return i(ZHIVA_SPACE_GAP); }
    public static boolean frontStarve() { return b(FRONT_STARVE); }
    public static boolean planetsEnabled() { return b(PLANETS_ENABLED); }
    public static boolean planetsLaunch() { return b(PLANETS_LAUNCH); }
    public static boolean breakerEnabled() { return b(BREAKER_ENABLED); }
    public static double breakerStrike() { return d(BREAKER_STRIKE); }
    public static double breakerLimit() { return d(BREAKER_LIMIT); }
    public static int breakerSeconds() { return i(BREAKER_SECONDS); }
    public static int breakerRadius() { return i(BREAKER_RADIUS); }
    public static int breakerDepth() { return i(BREAKER_DEPTH); }
    public static int breakerClear() { return i(BREAKER_CLEAR); }
    public static int planetsStage() { return i(PLANETS_STAGE); }
    public static double planetsRegrowDays() { return d(PLANETS_REGROW_DAYS); }
    public static double planetsRegrowTell() { return d(PLANETS_REGROW_TELL); }
    public static double planetsScoreDistance() { return d(PLANETS_SCORE_DISTANCE); }
    public static int planetsSpawnMin() { return i(PLANETS_SPAWN_MIN); }
    public static int planetsSpawnMax() { return i(PLANETS_SPAWN_MAX); }
    public static int planetsSpawnsPerSecond() { return i(PLANETS_SPAWNS); }
    public static double planetsLandingSafe() { return d(PLANETS_LANDING_SAFE); }
    public static int planetsLandingSafeSeconds() { return i(PLANETS_LANDING_SAFE_SECONDS); }
    public static int planetsCalamityWarning() { return i(PLANETS_CALAMITY_WARNING); }
    public static int planetsCalamityMin() { return i(PLANETS_CALAMITY_MIN); }
    public static int planetsCalamityMax() { return i(PLANETS_CALAMITY_MAX); }
    public static int planetsCalamityNear() { return i(PLANETS_CALAMITY_NEAR); }
    public static int planetsCalamityLost() { return i(PLANETS_CALAMITY_LOST); }
    public static int planetsCalamityBackMin() { return i(PLANETS_CALAMITY_BACK_MIN); }
    public static int planetsCalamityBackMax() { return i(PLANETS_CALAMITY_BACK_MAX); }
    public static double planetsHearthPoints() { return d(PLANETS_HEARTH_POINTS); }
    public static int planetsHearthGuard() { return i(PLANETS_HEARTH_GUARD); }
    public static int planetsFirstHearthMin() { return i(PLANETS_FIRST_HEARTH_MIN); }
    public static int planetsFirstHearthMax() { return i(PLANETS_FIRST_HEARTH_MAX); }
    public static double planetsAirPoints() { return d(PLANETS_AIR_POINTS); }
    public static int planetsAirMax() { return i(PLANETS_AIR_MAX); }
    public static int planetsAirSeconds() { return i(PLANETS_AIR_SECONDS); }
    public static int planetsAirBlocks() { return i(PLANETS_AIR_BLOCKS); }
    public static double planetsAirQuiet() { return d(PLANETS_AIR_QUIET); }
    public static int planetsReturnSeconds() { return i(PLANETS_RETURN_SECONDS); }
    public static double planetsFuelReserve() { return d(PLANETS_FUEL_RESERVE); }
    public static double planetsSuitDurability() { return d(PLANETS_SUIT_DURABILITY); }
    public static int planetsSuitOxygen() { return i(PLANETS_SUIT_OXYGEN); }
    public static java.util.List<? extends String> planetsPoints() { return c(PLANETS_POINTS); }
    public static java.util.List<? extends String> planetsOpen() { return c(PLANETS_OPEN); }
    public static java.util.List<? extends String> planetsNoScore() { return c(PLANETS_NO_SCORE); }
    public static java.util.List<? extends String> planetsReturnFrom() { return c(PLANETS_RETURN_FROM); }
    public static double nexusHealth() { return d(NEXUS_HEALTH); }
    public static java.util.List<? extends String> bossMinMinutes() { return c(BOSS_MIN_MINUTES); }
    public static java.util.List<? extends String> eventRewards() { return c(EVENT_REWARDS); }
    public static int bossBurstSeconds() { return c(BOSS_BURST); }
    public static double bossPlayerRadius() { return d(BOSS_RADIUS); }
    public static double frontRest() { return d(FRONT_REST); }
    public static double frontStart() { return d(FRONT_START); }
    public static double frontPerDay() { return d(FRONT_PER_DAY); }
    public static double frontMax() { return d(FRONT_MAX); }
    public static double frontSpawnSafe() { return d(FRONT_SPAWN_SAFE); }
    public static double frontSpawnShare() { return d(FRONT_SPAWN_SHARE); }
    public static double frontEdgeShare() { return d(FRONT_EDGE_SHARE); }
    public static double frontFarShare() { return d(FRONT_FAR_SHARE); }
    public static boolean dwellersEnabled() { return b(DWELLERS_ENABLED); }
    public static int dwellersReach() { return i(DWELLERS_REACH); }
    public static int dwellersAway() { return i(DWELLERS_AWAY); }
    public static int dwellersArea() { return i(DWELLERS_AREA); }
    public static int dwellersMin() { return i(DWELLERS_MIN); }
    public static int dwellersMax() { return i(DWELLERS_MAX); }
    public static int dwellersRefill() { return i(DWELLERS_REFILL); }
    public static int dwellersRefillSeconds() { return i(DWELLERS_REFILL_SECONDS); }
    public static java.util.List<? extends String> dwellersLabMobs() { return c(DWELLERS_LAB_MOBS); }
    public static java.util.List<? extends String> dwellersExcept() { return c(DWELLERS_EXCEPT); }
    public static int frontMobsPerPlayer() { return i(FRONT_MOBS_PER_PLAYER); }
    public static int frontHearthSeconds() { return i(FRONT_HEARTH_SECONDS); }
    public static int frontHearthsNear() { return i(FRONT_HEARTHS_NEAR); }
    public static int frontHearthMin() { return i(FRONT_HEARTH_MIN); }
    public static int frontHearthMax() { return i(FRONT_HEARTH_MAX); }
    public static double frontHearthPush() { return d(FRONT_HEARTH_PUSH); }
    public static int frontHordeStage() { return i(FRONT_HORDE_STAGE); }
    public static int frontHordeMinutes() { return i(FRONT_HORDE_MINUTES); }
    public static int frontHordeCount() { return i(FRONT_HORDE_COUNT); }
    public static java.util.List<? extends String> frontMobs() { return c(FRONT_MOBS); }
    public static java.util.List<? extends String> frontHordeMobs() { return c(FRONT_HORDE_MOBS); }
    public static java.util.List<? extends String> frontGrowth() { return c(FRONT_GROWTH); }
    public static java.util.List<? extends String> zonesInfectionStubTypes() { return c(ZONES_INFECTION_STUB); }
    public static boolean protectionEnabled() { return b(PROTECTION_ENABLED); }
    public static int protectionMargin() { return i(PROTECTION_MARGIN); }
    public static int protectionOpLevel() { return i(PROTECTION_OP_LEVEL); }
    public static java.util.List<? extends String> protectionStructures() { return c(PROTECTION_STRUCTURES); }
    public static java.util.List<? extends String> protectionNoTeleportInto() { return c(PROTECTION_NO_TELEPORT); }
    public static java.util.List<? extends String> protectionSporeNamespaces() { return c(PROTECTION_SPORE_NAMESPACES); }
    public static java.util.List<? extends String> protectionGuardTypes() { return c(PROTECTION_GUARD_TYPES); }
    public static int orionFinaleStage() { return i(ORION_FINALE_STAGE); }
    public static int sporeOpenStage() { return i(SPORE_OPEN_STAGE); }
    public static int hostileSkiesRaidStage() { return i(SKIES_RAID_STAGE); }

    public static double zhivaDeviceReach() {
        return SPEC.isLoaded() ? ZHIVA_DEVICE_REACH.get() : ZHIVA_DEVICE_REACH.getDefault();
    }

    // --- knowledge ---
    public static boolean catChatterEnabled() { return b(CAT_CHATTER_ENABLED); }
    public static double catChatterRange() { return d(CAT_CHATTER_RANGE); }
    public static double catChatterHearRange() { return d(CAT_CHATTER_HEAR_RANGE); }
    public static int catChatterCooldownSeconds() { return i(CAT_CHATTER_COOLDOWN); }
    public static int catChatterReplyTicks() { return i(CAT_CHATTER_REPLY_TICKS); }
    public static boolean catReactionsEnabled() { return b(CAT_REACTIONS_ENABLED); }
    public static int catReactionCheckTicks() { return i(CAT_REACTION_CHECK_TICKS); }
    public static int catReactionCooldownSeconds() { return i(CAT_REACTION_COOLDOWN); }
    public static double catReactionRadius() { return d(CAT_REACTION_RADIUS); }
    public static double catLearnChance() { return d(CAT_LEARN_CHANCE); }
    public static java.util.List<? extends String> catInfectionEffects() { return c(CAT_INFECTION_EFFECTS); }
    public static java.util.List<? extends String> knowledgeResultSlots() { return c(KNOWLEDGE_RESULT_SLOTS); }
    public static int knowledgeNoteLength() { return i(KNOWLEDGE_NOTE_LENGTH); }
    public static boolean worldKeepInventory() { return c(WORLD_KEEP_INVENTORY); }
    public static int shieldChunkRadius(int tier) { return i(SHIELD_CHUNK_RADIUS[tier]); }
    public static int shieldNotifyInterval() { return i(SHIELD_NOTIFY_INTERVAL); }
    public static double shieldHeatMultiplier(int tier) { return d(SHIELD_HEAT_MULT[tier]); }
    public static double shieldHeatMax() { return d(SHIELD_HEAT_MAX); }
    public static double shieldHeatCoolPerSecond() { return d(SHIELD_HEAT_COOL); }
    public static double shieldHeatProjectile() { return d(SHIELD_HEAT_PROJECTILE); }
    public static double shieldHeatBullet() { return d(SHIELD_HEAT_BULLET); }
    public static double shieldHeatExplosion() { return d(SHIELD_HEAT_EXPLOSION); }
    public static double shieldHeatFlyerPerSecond() { return d(SHIELD_HEAT_FLYER); }
    public static int shieldOverheatSeconds() { return i(SHIELD_OVERHEAT_SECONDS); }
    public static double shieldStress(int tier) { return d(SHIELD_STRESS[tier]); }
    public static int shieldMinRpm() { return i(SHIELD_MIN_RPM); }
    public static int shieldScanInterval() { return i(SHIELD_SCAN_INTERVAL); }
    public static double shieldFlyerDamage() { return d(SHIELD_FLYER_DAMAGE); }
    public static int shieldRingInterval() { return i(SHIELD_RING_INTERVAL); }
    public static int shieldStage(int tier) { return i(SHIELD_STAGE[tier]); }
    @SuppressWarnings("unchecked")
    public static java.util.List<String> shopEntries() { return (java.util.List<String>) (java.util.List<?>) c(SHOP_ENTRIES); }
    public static int shopSyncSeconds() { return i(SHOP_SYNC_SECONDS); }
    public static boolean cyberEnabled() { return c(CYBER_ENABLED); }
    public static boolean mobChromeEnabled() { return SPEC.isLoaded() ? MOB_CHROME_ENABLED.get() : MOB_CHROME_ENABLED.getDefault(); }
    public static boolean mobChromeStripOld() { return SPEC.isLoaded() ? MOB_CHROME_STRIP_OLD.get() : MOB_CHROME_STRIP_OLD.getDefault(); }
    public static double mobChromeMaxShare() { return SPEC.isLoaded() ? MOB_CHROME_MAX_SHARE.get() : MOB_CHROME_MAX_SHARE.getDefault(); }
    public static java.util.List<? extends String> mobChromeSettings() { return SPEC.isLoaded() ? MOB_CHROME_SETTINGS.get() : MOB_CHROME_SETTINGS.getDefault(); }
    public static int cyberStart() { return i(CYBER_START); }
    public static int cyberKnowledgeTenths() { return i(CYBER_KNOWLEDGE_TENTHS); }
    public static int cyberEncounterTenths() { return i(CYBER_ENCOUNTER_TENTHS); }
    public static int cyberFeatTenths() { return i(CYBER_FEAT_TENTHS); }
    @SuppressWarnings("unchecked")
    public static java.util.List<Integer> cyberStageBonus() { return (java.util.List<Integer>) (java.util.List<?>) c(CYBER_STAGE_BONUS); }
    public static int cyberCreatePercent() { return i(CYBER_CREATE_PERCENT); }
    public static int cyberSyncSeconds() { return i(CYBER_SYNC_SECONDS); }
    public static int bondPointsPerKnowledge() { return i(BOND_POINTS_PER_KNOWLEDGE); }
    public static int bondPointsPerEncounter() { return i(BOND_POINTS_PER_ENCOUNTER); }
    public static int bondPointsPerFeat() { return i(BOND_POINTS_PER_FEAT); }
    @SuppressWarnings("unchecked")
    public static java.util.List<Integer> bondLevels() { return (java.util.List<Integer>) (java.util.List<?>) c(BOND_LEVELS); }
    public static int bondWarnLevel() { return i(BOND_WARN_LEVEL); }
    public static int bondGiftLevel() { return i(BOND_GIFT_LEVEL); }
    public static int bondGiftDeeds() { return i(BOND_GIFT_DEEDS); }
    public static int bondGiftPlayMinutes() { return i(BOND_GIFT_PLAY_MINUTES); }
    public static int bondCoinLevel() { return i(BOND_COIN_LEVEL); }
    public static int bondCoinsForKnowledge() { return i(BOND_COINS_FOR_KNOWLEDGE); }
    public static java.util.List<? extends Integer> bondCoinHourCap() { return c(BOND_COIN_HOUR_CAP); }
    public static String bondCoinItem() { return c(BOND_COIN_ITEM); }
    @SuppressWarnings("unchecked")
    public static java.util.List<String> shieldHostileProjectiles() { return (java.util.List<String>) (java.util.List<?>) SHIELD_HOSTILE_PROJECTILES.get(); }
    public static int knowledgeFeatCheckSeconds() { return i(KNOWLEDGE_FEAT_CHECK); }
    public static int knowledgeFeatSlowSeconds() { return i(KNOWLEDGE_FEAT_SLOW); }
    public static int knowledgeFeatGunnerRadius() { return i(KNOWLEDGE_FEAT_GUNNER); }
    public static int knowledgeFeatNearRadius() { return i(KNOWLEDGE_FEAT_NEAR); }
    public static int knowledgeChainDelaySeconds() { return i(KNOWLEDGE_CHAIN_DELAY); }
    /** Доля умений стадии для испытания, %. */
    public static int knowledgeTrialPercent(int stage) {
        java.util.List<? extends Integer> list = c(KNOWLEDGE_TRIAL_PERCENT);
        if (list.isEmpty()) return 100;
        return list.get(Math.max(0, Math.min(stage, list.size()) - 1));
    }
    public static boolean knowledgeRecipeStages() { return b(KNOWLEDGE_RECIPE_STAGES); }
    /** Стадия открывает следующую сама по порогу знаний. */
    public static boolean knowledgeAutoAdvance(int stage) { return c(KNOWLEDGE_AUTO_ADVANCE).contains(stage); }
    public static java.util.List<? extends String> knowledgeNaturalItems() { return c(KNOWLEDGE_NATURAL_ITEMS); }
    public static int knowledgeRecipeStageIterations() { return i(KNOWLEDGE_RECIPE_STAGE_ITERATIONS); }
    public static boolean knowledgeIngredientCheck() { return b(KNOWLEDGE_INGREDIENT_CHECK); }
    public static java.util.List<? extends String> knowledgeOreMasks() { return c(KNOWLEDGE_ORE_MASKS); }
    public static java.util.List<? extends String> knowledgeDimensionStages() { return c(KNOWLEDGE_DIMENSION_STAGES); }
    public static boolean knowledgeEnabled() { return b(KNOWLEDGE_ENABLED); }
    public static boolean knowledgeCreativeBypass() { return b(KNOWLEDGE_CREATIVE_BYPASS); }
    public static int knowledgeDefaultStage() { return i(KNOWLEDGE_DEFAULT_STAGE); }
    public static java.util.List<? extends String> knowledgeItemStages() { return c(KNOWLEDGE_ITEM_STAGES); }
    public static RecipeViewer knowledgeRecipeViewer() { return c(KNOWLEDGE_RECIPE_VIEWER); }
    public static int knowledgeOrionViewerStage() { return c(KNOWLEDGE_ORION_VIEWER_STAGE); }
    public static int knowledgeLookTicks() { return i(KNOWLEDGE_LOOK_TICKS); }
    public static int knowledgeLookInterval() { return i(KNOWLEDGE_LOOK_INTERVAL); }
    public static double knowledgeLookBlockRange() { return d(KNOWLEDGE_LOOK_BLOCK_RANGE); }
    public static double knowledgeLookEntityRange() { return d(KNOWLEDGE_LOOK_ENTITY_RANGE); }
    public static int knowledgeInventoryInterval() { return i(KNOWLEDGE_INVENTORY_INTERVAL); }
    public static boolean knowledgeCrystalConsumed() { return b(KNOWLEDGE_CRYSTAL_CONSUMED); }
    public static int knowledgeCommandPermission() { return i(KNOWLEDGE_COMMAND_PERMISSION); }

    // --- events ---
    public static int eventsCommandPermission() { return i(EVENTS_COMMAND_PERMISSION); }
    public static boolean eventsPauseWhenEmpty() { return b(EVENTS_PAUSE_WHEN_EMPTY); }
    public static boolean eventsSleepCounts() { return b(EVENTS_SLEEP_COUNTS); }
    public static int eventsBarInterval() { return i(EVENTS_BAR_INTERVAL); }
    // --- события задачи 22 ---
    public static boolean zombieBreakDoors() { return b(zombieDoors); }
    public static double zombieExtraPerDay() { return d(zombieGrowth); }
    public static java.util.List<? extends String> bossStages() { return c(bossStages); }
    public static int nukeCountdownDays() { return i(nukeDays); }
    public static boolean nukeRealTime() { return b(nukeRealTime); }
    public static double nukePower() { return d(nukePower); }
    public static boolean nukeFire() { return b(nukeFire); }
    public static double nukeRadiationRadius() { return d(nukeRadius); }
    public static int nukeFalloutDays() { return i(nukeFallout); }
    public static String nukeRadiationEffect() { return SPEC.isLoaded() ? nukeEffect.get() : nukeEffect.getDefault(); }
    public static java.util.List<? extends String> nukeFallbackProtection() { return c(nukeProtection); }
    public static double nukeShieldHeat() { return d(nukeShieldHeat); }
    public static boolean nukeShieldBlocksRadiation() { return b(nukeShieldBlocks); }
    public static boolean defenceEnabled() { return b(defenceOn); }
    public static int defenceStartMinutes() { return i(defenceStart); }
    public static int defenceKills() { return i(defenceKills); }
    public static int defenceGroup() { return i(defenceGroup); }
    public static int defenceInterval() { return i(defenceInterval); }
    public static int defenceNear() { return i(defenceNear); }
    public static java.util.List<? extends String> defenceMachines() { return c(defenceMachines); }
    public static int defenceTitanMinutes() { return i(defenceTitan); }
    public static int defenceGunshipDays() { return i(defenceGunship); }
    public static int defenceNukeDays() { return i(defenceNuke); }
    public static int defenceWarnMinutes() { return i(defenceWarn); }
    public static int defenceSoonMinutes() { return i(defenceSoon); }
    public static int marauderDays() { return i(marauderDays); }
    public static int marauderLevel() { return i(marauderLevel); }
    public static int marauderShipCount() { return i(marauderShipCount); }
    public static java.util.List<? extends String> marauderShips() { return c(marauderShips); }
    public static int marauderLootRadius() { return i(marauderLootRadius); }
    public static int marauderLootStacks() { return i(marauderLootStacks); }
    public static int marauderCarryStacks() { return i(marauderCarryStacks); }
    public static double missileDistance() { return d(missileDistance); }
    public static double missileHeight() { return d(missileHeight); }
    public static double missileSpeed() { return d(missileSpeed); }
    public static double interceptRadius() { return d(interceptRadius); }
    public static int interceptHits() { return i(interceptHits); }
    public static java.util.List<? extends String> interceptorTypes() { return c(interceptorTypes); }
    public static boolean warheadBreakable() { return b(warheadBreakable); }
    /** Для GameTest: полёт короче и быстрее. Вернуть прежние значения обязательно. */
    public static void missileForTests(double distance, double height, double speed) {
        missileDistance.set(distance);
        missileHeight.set(height);
        missileSpeed.set(speed);
    }
    public static int outbreakDays() { return i(outbreakDays); }
    public static int outbreakInterval() { return i(outbreakInterval); }
    public static int outbreakCount() { return i(outbreakCount); }
    public static int outbreakMinDistance() { return i(outbreakMin); }
    public static int outbreakMaxDistance() { return i(outbreakMax); }
    public static java.util.List<? extends String> outbreakSporeMobs() { return c(outbreakSpore); }
    public static java.util.List<? extends String> outbreakMachines() { return c(outbreakMachines); }
    public static int noticedMinutes() { return i(noticedMinutes); }
    public static int noticedAlarm() { return i(noticedAlarm); }
    public static java.util.List<? extends String> builderNicks() { return c(BUILDER_NICKS); }
    public static boolean builderHomeTrial() { return b(BUILDER_HOME_TRIAL); }
    public static int builderActiveDays() { return i(builderActiveDays); }
    public static int builderNoteLength() { return i(builderNoteLength); }
    public static int builderRequestRadius() { return i(builderRequestRadius); }
    public static int builderScanCells() { return i(builderScanCells); }
    public static java.util.List<? extends Integer> builderQualityMarks() { return c(builderQualityMarks); }
    public static int meteorDays() { return i(meteorDays); }
    public static int meteorInterval() { return i(meteorInterval); }
    public static double meteorChance() { return d(meteorChance); }
    public static int meteorMinDistance() { return i(meteorMin); }
    public static int meteorMaxDistance() { return i(meteorMax); }
    public static double meteorPower() { return d(meteorPower); }
    public static int meteorAliens() { return i(meteorAliens); }
    public static java.util.List<? extends String> meteorAlienTypes() { return c(meteorAlienTypes); }
    public static java.util.List<? extends String> meteorOres() { return c(meteorOres); }
    public static int fullMoonNights() { return i(moonNights); }
    public static double fullMoonHealth() { return d(moonHealth); }
    public static double fullMoonDamage() { return d(moonDamage); }
    public static double fullMoonSpeed() { return d(moonSpeed); }
    public static double fullMoonExtraChance() { return d(moonExtra); }
    public static int weatherDays() { return i(weatherDays); }
    public static boolean fixShipAir() { return b(fixShipAir); }
    public static boolean fixShipPreload() { return b(fixShipPreload); }
    public static boolean fixArrows() { return b(fixArrows); }
    public static boolean newYearAuto() { return c(newYearAuto); }
    public static String newYearFrom() { return SPEC.isLoaded() ? newYearFrom.get() : newYearFrom.getDefault(); }
    public static String newYearTo() { return SPEC.isLoaded() ? newYearTo.get() : newYearTo.getDefault(); }
    public static String newYearZone() { return SPEC.isLoaded() ? newYearZone.get() : newYearZone.getDefault(); }
    public static int newYearSoon() { return i(newYearSoon); }
    public static String weatherSnowMode() { return SPEC.isLoaded() ? weatherSnowMode.get() : weatherSnowMode.getDefault(); }
    public static int weatherSnowLayers() { return i(weatherLayers); }
    public static boolean storyEnabled() { return b(storyOn); }
    public static java.util.List<? extends String> storyTable() { return c(STORY_TABLE); }
    public static int storyWarnMinutes() { return i(storyWarn); }
    public static double storyChance() { return d(storyChance); }
    public static int storyGapDays() { return i(storyGap); }
    public static int storyMinPlayers() { return i(storyPlayers); }
    public static java.util.List<? extends String> storySmall() { return c(storySmall); }

    public static int zombieDays() { return i(ZOMBIE_DAYS); }
    public static dev.rezus.vivacore.events.ZombieEvent.After zombieAfter() { return c(ZOMBIE_AFTER); }
    public static java.util.List<? extends String> zombieKeep() { return c(ZOMBIE_KEEP); }
    public static int raidDays() { return i(RAID_DAYS); }
    public static int raidLevel() { return i(RAID_LEVEL); }
    public static int raidBaseWaves() { return i(RAID_BASE_WAVES); }
    public static int bossDays() { return i(BOSS_DAYS); }
    public static double bossMinDistance() { return d(BOSS_MIN_DISTANCE); }
    public static double bossMaxDistance() { return d(BOSS_MAX_DISTANCE); }
    public static double bossHomeDistance() { return d(BOSS_HOME_DISTANCE); }
    public static double bossNotice() { return d(BOSS_NOTICE); }
    public static dev.rezus.vivacore.events.BossHuntEvent.Announce bossAnnounce() { return c(BOSS_ANNOUNCE); }
    public static boolean bossGlowing() { return b(BOSS_GLOWING); }
    public static java.util.List<? extends String> bossTypes() { return c(BOSS_TYPES); }
    public static double bloodMoonHealth() { return d(BLOODMOON_HEALTH); }
    public static double bloodMoonDamage() { return d(BLOODMOON_DAMAGE); }
    public static double bloodMoonSpeed() { return d(BLOODMOON_SPEED); }
    public static double bloodMoonNotice() { return d(BLOODMOON_NOTICE); }
    public static int springDays() { return i(SPRING_DAYS); }
    public static int springRadius() { return i(SPRING_RADIUS); }
    public static int springGrowthTries() { return i(SPRING_GROWTH_TRIES); }
}
