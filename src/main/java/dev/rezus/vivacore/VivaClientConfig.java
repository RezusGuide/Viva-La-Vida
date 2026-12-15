package dev.rezus.vivacore;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Клиентский конфиг Viva Core (config/vivacore-client.toml): только то, что видит сам игрок. */
public final class VivaClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue SWARM_UNITS;
    /** Символ Живы: солнце и росток — решение Батыра (15.12.2026). */
    public static final int DEFAULT_EMBLEM = 2;
    public static final ModConfigSpec.IntValue TABLET_EMBLEM;
    public static final ModConfigSpec.DoubleValue TRACER_SPEED;
    public static final ModConfigSpec.DoubleValue TRACER_LENGTH;
    public static final ModConfigSpec.DoubleValue TRACER_WIDTH;
    public static final ModConfigSpec.DoubleValue FLASH_SIZE;
    public static final ModConfigSpec.DoubleValue NEAR_CAMERA;

    static {
        BUILDER.comment("Армия ОРИОНа: отрисовка").push("army");
        SWARM_UNITS = BUILDER
                .comment("Сколько моделек рисуется вокруг одной сущности «рой» (на сервере рой — одна сущность)")
                .defineInRange("swarmUnits", 40, 1, 200);
        TRACER_SPEED = BUILDER
                .comment("Трассер пули (задача 9): скорость полёта черты, блоков за тик")
                .defineInRange("tracerSpeed", 6.0, 0.5, 64.0);
        TRACER_LENGTH = BUILDER
                .comment("Длина черты трассера, блоки")
                .defineInRange("tracerLength", 2.0, 0.1, 16.0);
        TRACER_WIDTH = BUILDER
                .comment("Толщина черты трассера, блоки")
                .defineInRange("tracerWidth", 0.04, 0.005, 0.5);
        FLASH_SIZE = BUILDER
                .comment("Задача 11: полуразмер вспышки выстрела, блоки (было 0.35 — квадрат 0.7 у камеры закрывал обзор)")
                .defineInRange("muzzleFlashSize", 0.15, 0.02, 1.0);
        NEAR_CAMERA = BUILDER
                .comment("Вспышки, трассеры и снаряды ОРИОНа ближе этого к камере не рисуются (иначе заслоняют экран), блоки")
                .defineInRange("hideNearCamera", 1.5, 0.0, 8.0);
        BUILDER.pop();
        BUILDER.comment("Планшет знаний (задача 13)").push("tablet");
        TABLET_EMBLEM = BUILDER
                .comment("Символ Живы на знамёнах: 1 — ветвь, 2 — солнце и росток, 3 — колосья")
                .defineInRange("emblem", DEFAULT_EMBLEM, 1, 3);
        BUILDER.pop();
        BUILDER.comment("Купол щита (задача 19)").push("shield");
        SHIELD_DOME_ALPHA = BUILDER.comment("Непрозрачность купола, 0 — купол не рисуется")
                .defineInRange("domeAlpha", 0.12, 0.0, 1.0);
        SHIELD_DOME_SEGMENTS = BUILDER.comment("Сегментов по кругу (меньше — быстрее, угловатее)")
                .defineInRange("domeSegments", 32, 8, 128);
        BUILDER.pop();
        BUILDER.comment("Окно реплик Живы с портретом (задача 19, п. 12)").push("zhivaDialog");
        DIALOG_ENABLED = BUILDER.comment("Показывать окно; выкл — реплики только в чате").define("enabled", true);
        DIALOG_SECONDS = BUILDER.comment("Сколько секунд окно висит после того, как текст допечатан")
                .defineInRange("seconds", 6, 1, 120);
        DIALOG_CHARS_PER_SECOND = BUILDER.comment("Скорость печати текста, букв в секунду (0 — сразу целиком)")
                .defineInRange("charsPerSecond", 40, 0, 1000);
        DIALOG_PORTRAIT_SIZE = BUILDER.comment("Размер портрета в единицах интерфейса").defineInRange("portraitSize", 64, 24, 256);
        DIALOG_TOP = BUILDER.comment("Отступ окна от верха экрана (поднять ниже, если мешают полосы боссов)").defineInRange("top", 6, 0, 400);
        BUILDER.pop();
    }

    public static final ModConfigSpec.BooleanValue DIALOG_ENABLED;
    public static final ModConfigSpec.IntValue DIALOG_SECONDS, DIALOG_CHARS_PER_SECOND, DIALOG_PORTRAIT_SIZE, DIALOG_TOP;

    public static final ModConfigSpec.DoubleValue SHIELD_DOME_ALPHA;
    public static final ModConfigSpec.IntValue SHIELD_DOME_SEGMENTS;

    public static final ModConfigSpec SPEC = BUILDER.build();

    private VivaClientConfig() {}

    private static double d(ModConfigSpec.DoubleValue v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    public static double tracerSpeed() { return d(TRACER_SPEED); }
    public static double tracerLength() { return d(TRACER_LENGTH); }
    public static double tracerWidth() { return d(TRACER_WIDTH); }
    public static double muzzleFlashSize() { return d(FLASH_SIZE); }
    public static double hideNearCamera() { return d(NEAR_CAMERA); }

    private static int i(ModConfigSpec.IntValue v) { return SPEC.isLoaded() ? v.get() : v.getDefault(); }
    public static boolean dialogEnabled() { return SPEC.isLoaded() ? DIALOG_ENABLED.get() : DIALOG_ENABLED.getDefault(); }
    public static int dialogSeconds() { return i(DIALOG_SECONDS); }
    public static int dialogCharsPerSecond() { return i(DIALOG_CHARS_PER_SECOND); }
    public static int dialogPortraitSize() { return i(DIALOG_PORTRAIT_SIZE); }
    public static int dialogTop() { return i(DIALOG_TOP); }
    public static double shieldDomeAlpha() { return d(SHIELD_DOME_ALPHA); }
    public static int shieldDomeSegments() { return SPEC.isLoaded() ? SHIELD_DOME_SEGMENTS.get() : SHIELD_DOME_SEGMENTS.getDefault(); }

    public static int tabletEmblem() { return SPEC.isLoaded() ? TABLET_EMBLEM.get() : TABLET_EMBLEM.getDefault(); }

    public static int swarmUnits() {
        return SPEC.isLoaded() ? SWARM_UNITS.get() : SWARM_UNITS.getDefault();
    }
}
