package dev.rezus.vivacore.army;

import java.util.Locale;
import javax.annotation.Nullable;

/**
 * Машины ОРИОНа (заметка «16 Враги-армия», раздел «Имена»). Внутренние id — нейтральные (как папки моделей).
 * Здесь — данные модели (хитбокс по габаритам модели, имена анимаций, длина анимации смерти) и значения
 * по умолчанию для конфига army.&lt;id&gt; (здоровье, скорость, броня, дистанция «огня», дальность обнаружения).
 * Баланс живёт в конфиге; эти числа — только стартовые значения.
 */
public enum MachineType {
    //            id                         движение          тяж.   зараж. ширина высота яйцо-основа  яйцо-пятна  move    idle    death   смерть(тики) здоровье скорость броня огонь обнаруж.
    SCOUT_DRONE("scout_drone", Movement.FLYING, false, false, 1.2f, 0.9f, 0xF2C230, 0x111214, "fly", "idle", null, 10, 12, 0.4, 0, 12, 24),
    SCOUT_DRONE_INFECTED("scout_drone_infected", Movement.FLYING, false, true, 1.2f, 0.9f, 0xF2C230, 0xA8494A, "fly", "idle", null, 10, 16, 0.35, 0, 10, 24),
    INFANTRY_LIGHT("infantry_light", Movement.GROUND, false, false, 0.7f, 1.95f, 0x3A3E47, 0x9FD3FF, "walk", "idle", "death", 30, 20, 0.25, 2, 14, 24),
    INFANTRY_LIGHT_INFECTED("infantry_light_infected", Movement.GROUND, false, true, 0.7f, 1.95f, 0x3A3E47, 0xA8494A, "walk", "idle", "death", 30, 26, 0.22, 2, 10, 24),
    INFANTRY_HEAVY("infantry_heavy", Movement.GROUND, false, false, 1.2f, 2.5f, 0xC99A1E, 0x1D1F24, "walk", "idle", "death", 32, 40, 0.2, 8, 12, 24),
    INFANTRY_HEAVY_INFECTED("infantry_heavy_infected", Movement.GROUND, false, true, 1.2f, 2.5f, 0xC99A1E, 0x7A2F2F, "walk", "idle", "death", 32, 50, 0.18, 8, 10, 24),
    SNIPER("sniper", Movement.GROUND, false, false, 0.7f, 1.95f, 0x111214, 0xD8302A, "walk", "idle", "death", 30, 16, 0.25, 1, 32, 40),
    MECH_WALKER("mech_walker", Movement.GROUND, true, false, 2.2f, 3.0f, 0x8A9099, 0xF2C230, "walk", "idle", "death", 44, 120, 0.18, 14, 20, 32),
    MECH_WALKER_INFECTED("mech_walker_infected", Movement.GROUND, true, true, 2.2f, 3.0f, 0x8A9099, 0xA8494A, "walk", "idle", "death", 44, 140, 0.16, 14, 16, 32),
    TANK("tank", Movement.GROUND, true, false, 2.6f, 2.0f, 0x2B2E35, 0x8A9099, "move", "idle", "death", 40, 160, 0.15, 18, 24, 40),
    HELICOPTER("helicopter", Movement.FLYING, true, false, 2.4f, 1.6f, 0x3A3E47, 0xD8302A, "fly", "hover", "death", 50, 80, 0.5, 8, 24, 48),
    SWARM_UNIT("swarm_unit", Movement.FLYING, false, false, 1.5f, 1.5f, 0x111214, 0x45D16B, "fly", "fly", "death", 10, 30, 0.45, 0, 0.5, 24),
    CORE_GUARDIAN("core_guardian", Movement.GROUND, false, false, 3.0f, 4.2f, 0xD8302A, 0xF2C230, "walk", "phase1_idle", "death", 60, 400, 0.2, 20, 28, 40),
    /** Рейдовый босс: мех-титан в 30 блоков (луч, ракеты, топот, пулемёт) — {@link MechTitan}. Заражённой версии нет. */
    MECH_TITAN("mech_titan", Movement.GROUND, true, false, 10f, 30f, 0x3A3E47, 0xD8302A, "walk", "idle", "death", 100, 1000, 0.2, 20, 16, 64),
    /** Дрон-наводчик: висит над игроком, пока жив — армия знает, где игрок ({@link SpotterDrone}). Безоружный. */
    SPOTTER_DRONE("spotter_drone", Movement.FLYING, false, false, 1.0f, 0.8f, 0xE6E6EA, 0xD8302A, "fly", "idle", null, 10, 14, 0.5, 0, 0, 48),
    /** Вертолёт-босс: очередь, самонаводящиеся ракеты, бомбёжка ({@link Gunship}). Заражённой версии нет. */
    GUNSHIP("gunship", Movement.FLYING, true, false, 2.4f, 1.6f, 0x1D1F24, 0xD8302A, "fly", "hover", "death", 50, 500, 0.6, 16, 48, 96);

    public enum Movement { GROUND, FLYING, STATIC }

    public final String id;
    public final Movement movement;
    /** Тяжёлая техника: лимит на группу игроков, исчезает без игроков рядом. */
    public final boolean heavy;
    /** Заражённая версия: её ведёт заражение — отмена программы ОРИОНа её не отключает, тревогу не поднимает. */
    public final boolean infected;
    public final float width, height;
    public final int eggPrimary, eggSecondary;
    public final String animMove, animIdle;
    @Nullable
    public final String animDeath;
    /** Сколько тиков сущность лежит мёртвой (под длину анимации death). */
    public final int deathTicks;
    public final double defaultHealth, defaultSpeed, defaultArmor, defaultFireRange, defaultDetectRange;

    MachineType(String id, Movement movement, boolean heavy, boolean infected, float width, float height,
                int eggPrimary, int eggSecondary, String animMove, String animIdle, @Nullable String animDeath,
                int deathTicks, double health, double speed, double armor, double fireRange, double detectRange) {
        this.id = id;
        this.movement = movement;
        this.heavy = heavy;
        this.infected = infected;
        this.width = width;
        this.height = height;
        this.eggPrimary = eggPrimary;
        this.eggSecondary = eggSecondary;
        this.animMove = animMove;
        this.animIdle = animIdle;
        this.animDeath = animDeath;
        this.deathTicks = deathTicks;
        this.defaultHealth = health;
        this.defaultSpeed = speed;
        this.defaultArmor = armor;
        this.defaultFireRange = fireRange;
        this.defaultDetectRange = detectRange;
    }

    /** Оружие машины (задача 7). Числа — конфиг army.&lt;id&gt;.*. */
    public enum Weapon { NONE, DRONE, RIFLE, CANNON, SNIPER, HELICOPTER, MECH, TANK, SWARM, TITAN, GUNSHIP, GUARDIAN }

    public Weapon weapon() {
        return switch (this) {
            case SCOUT_DRONE -> Weapon.DRONE;
            case INFANTRY_LIGHT, INFANTRY_LIGHT_INFECTED -> Weapon.RIFLE;
            case INFANTRY_HEAVY, INFANTRY_HEAVY_INFECTED -> Weapon.CANNON;
            case SNIPER -> Weapon.SNIPER;
            case HELICOPTER -> Weapon.HELICOPTER;
            case MECH_WALKER, MECH_WALKER_INFECTED -> Weapon.MECH;
            case TANK -> Weapon.TANK;
            case SWARM_UNIT -> Weapon.SWARM;
            case MECH_TITAN -> Weapon.TITAN; // своё оружие — MechTitan, MachineCombat его не трогает
            case GUNSHIP -> Weapon.GUNSHIP; // очередь — MachineCombat, ракеты и бомбы — Gunship
            case CORE_GUARDIAN -> Weapon.GUARDIAN; // пушка, удар, ракеты, фазы — CoreGuardian
            default -> Weapon.NONE; // наводчик только показывает цель, заражённый дрон кидает споры (Reach)
        };
    }

    /** Щит спереди (тяжёлый штурмовик): урон в лоб снижен. */
    public boolean shielded() {
        return this == INFANTRY_HEAVY || this == INFANTRY_HEAVY_INFECTED;
    }

    /**
     * Стволы в координатах модели (px, модель смотрит в −Z, +X — правая сторона модели) — pivot костей muzzle*
     * из .geo.json агента моделей. На сервере моделей GeckoLib нет, поэтому позиции — данные здесь.
     * У вертолёта: [0] — пулемёт, [1], [2] — ракетные блоки.
     */
    public float[][] muzzles() {
        return switch (this) {
            case INFANTRY_LIGHT, INFANTRY_LIGHT_INFECTED -> new float[][] {{-4.2f, 14f, -9.8f}};
            case INFANTRY_HEAVY, INFANTRY_HEAVY_INFECTED -> new float[][] {{-12f, 16f, -8f}};
            case SNIPER -> new float[][] {{-4.2f, 14f, -22.1f}};
            case HELICOPTER, GUNSHIP -> new float[][] {{0f, 3.1f, -19.6f}, {-9f, 8.5f, -7.7f}, {9f, 8.5f, -7.7f}};
            case MECH_WALKER, MECH_WALKER_INFECTED -> new float[][] {{-15.7f, 34.4f, -22f}, {15.7f, 34.4f, -22f}};
            case TANK -> new float[][] {{0f, 18.8f, -30f}};
            // страж ядра: [0] пушка правой руки (поднятой в attack_cannon), [1] ядро — ракеты по летящим
            case CORE_GUARDIAN -> new float[][] {{-11.5f, 30f, -16f}, {0f, 42f, -6f}};
            // титан (art/titan/make_titan.py): [0] лучевое ядро, [1..6] ракетные трубы, [7] пулемёт
            case MECH_TITAN -> new float[][] {{0f, 44.5f, -13.5f},
                    {-21.5f, 56f, -8f}, {-19f, 56f, -8f}, {-16.5f, 56f, -8f}, {21.5f, 56f, -8f}, {19f, 56f, -8f}, {16.5f, 56f, -8f},
                    {18f, 29f, -23.5f}};
            default -> new float[][] {{0f, height * 8f, 0f}};
        };
    }

    /**
     * Сдвиг модели вверх при отрисовке, px: у меха и стража ядра геометрия уходит ниже ног (до −7 / −7.5 px) —
     * без сдвига ступни проваливаются в землю. Позиции стволов на сервере сдвигаются так же.
     */
    public float modelOffsetPx() {
        return switch (this) {
            case MECH_WALKER, MECH_WALKER_INFECTED -> 7f;
            case CORE_GUARDIAN -> 7.5f;
            default -> 0f;
        };
    }

    /** Имя анимации выстрела (без префикса) или null. */
    @Nullable
    public String shootAnim() {
        return switch (weapon()) {
            case RIFLE, CANNON, SNIPER, HELICOPTER, TANK, GUNSHIP -> "shoot";
            case MECH -> "attack";
            default -> null;
        };
    }

    /** Заражённая версия, в которую машина превращается, если её убило заражение; null — версии нет (только дроп). */
    @Nullable
    public MachineType infectedVariant() {
        return switch (this) {
            case SCOUT_DRONE -> SCOUT_DRONE_INFECTED;
            case INFANTRY_LIGHT -> INFANTRY_LIGHT_INFECTED;
            case INFANTRY_HEAVY -> INFANTRY_HEAVY_INFECTED;
            case MECH_WALKER -> MECH_WALKER_INFECTED;
            default -> null;
        };
    }

    /**
     * Масштаб модели по умолчанию (задача 11: танк и вертолёт выглядели игрушечными) — конфиг army.&lt;id&gt;.scale.
     * Танк ×2 ≈ 6,5 × 4 × 4,2 блока (в нём уместились бы 4 человека), вертолёт ×2,6 ≈ 9,5 в длину и 4,3 в высоту
     * с винтом 7,2 (6 человек), мех ×1,45 ≈ 5 блоков в высоту. Заражённые — как исходные.
     */
    public double defaultScale() {
        return switch (this) {
            case TANK -> 2.0;
            case HELICOPTER -> 2.6;
            case MECH_WALKER, MECH_WALKER_INFECTED -> 1.45;
            case MECH_TITAN -> 7.5; // модель 64 px × 7,5 = 30 блоков
            case GUNSHIP -> 3.6; // модель вертолёта крупнее: ≈ 13 блоков в длину
            default -> 1.0;
        };
    }

    /** Хитбокс по умолчанию [ширина, высота] под масштаб модели — конфиг army.&lt;id&gt;.hitboxWidth / hitboxHeight. */
    public double[] defaultHitbox() {
        return switch (this) {
            case TANK -> new double[] {4.0, 4.0};
            case HELICOPTER -> new double[] {4.0, 4.2};
            case MECH_WALKER, MECH_WALKER_INFECTED -> new double[] {3.2, 5.0};
            case MECH_TITAN -> new double[] {10.0, 30.0};
            case GUNSHIP -> new double[] {5.5, 5.8};
            default -> new double[] {width, height};
        };
    }

    /** Помещается в пещеру (волна под землёй): дроны, рой, пехота. */
    public boolean fitsCave() {
        return switch (this) {
            case SCOUT_DRONE, SPOTTER_DRONE, SWARM_UNIT, INFANTRY_LIGHT, INFANTRY_HEAVY, SNIPER,
                 SCOUT_DRONE_INFECTED, INFANTRY_LIGHT_INFECTED, INFANTRY_HEAVY_INFECTED -> true;
            default -> false;
        };
    }

    /** Полное имя анимации GeckoLib: animation.&lt;id&gt;.&lt;name&gt;. */
    public String anim(String name) {
        return "animation." + id + "." + name;
    }

    /** Босс: не исчезает (страж ядра стоит, титан ходит). */
    public boolean boss() {
        return this == CORE_GUARDIAN || this == MECH_TITAN || this == GUNSHIP;
    }

    @Nullable
    public static MachineType byId(String id) {
        for (MachineType t : values()) {
            if (t.id.equals(id.toLowerCase(Locale.ROOT))) return t;
        }
        return null;
    }
}
