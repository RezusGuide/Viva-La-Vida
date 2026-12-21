package dev.rezus.vivacore.village.npc;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Числа жителей: config/vivacore-village-server.toml. */
public final class ResidentConfig {
    private ResidentConfig() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    static final List<String> DAY = List.of("6 exercise", "7 meal", "8 personal", "11 shop", "12 meal", "13 walk", "15 personal", "18 meal",
            "19 evening", "20 sleep");

    static final ModConfigSpec.BooleanValue ENABLED = B.comment("Жители деревни: ходят, спят, гуляют. Выключено — новых нет, а кто есть, стоит на месте").define("enabled", true);
    static final ModConfigSpec.BooleanValue ELDER_WALKS = B.comment("Староста гуляет по расписанию. Нет — весь день на своём месте").define("elderWalks", true);
    static final ModConfigSpec.ConfigValue<List<? extends String>> DISABLED = B.comment("Кого из жителей в деревне нет: id файла, например \"painter\"")
            .defineListAllowEmpty("disabled", List.of(), () -> "", o -> o instanceof String);
    static final ModConfigSpec.ConfigValue<List<? extends String>> SCHEDULE = B.comment(
            "Распорядок: «час дело», по возрастанию часа. Дела: exercise, meal, personal, shop, walk, evening, sleep").defineList("schedule", DAY, () -> "6 walk",
            o -> o instanceof String s && Schedule.parse(s) != null);
    static final ModConfigSpec.IntValue PERSONAL_MINUTES = B.comment("Сколько игровых минут длится одно личное дело (60 минут — 50 секунд)").defineInRange("personalMinutes", 90, 15, 720);
    static final ModConfigSpec.IntValue RADIUS = B.comment("Где искать кровати, грядки, цветы и воду: блоков от точки деревни. Вне деревни всё равно не берём").defineInRange("radius", 64, 16, 128);
    static final ModConfigSpec.IntValue SCAN_MINUTES = B.comment("Раз в сколько минут заново осматривать деревню (по чанку за тик)").defineInRange("scanMinutes", 5, 1, 120);
    static final ModConfigSpec.IntValue STUCK_SECONDS = B.comment("Житель застрял на столько секунд — облачко, и он дома").defineInRange("stuckSeconds", 30, 5, 600);
    static final ModConfigSpec.IntValue TRAVEL_SECONDS = B.comment("Дольше этого до места не идёт: возвращается домой").defineInRange("travelSeconds", 90, 20, 600);
    static final ModConfigSpec.IntValue SNAP_RADIUS = B.comment("После сна игроков и загрузки деревни житель сразу оказывается на месте, если ближе стольких блоков никого нет").defineInRange("snapRadius", 32, 0, 128);
    static final ModConfigSpec.IntValue ALARM_RADIUS = B.comment("Враг на поверхности ближе стольких блоков от точки деревни — все по домам. 0 — тревоги нет").defineInRange("alarmRadius", 48, 0, 128);
    static final ModConfigSpec.IntValue ALARM_SECONDS = B.comment("Сколько секунд после ухода врага ещё прячутся").defineInRange("alarmSeconds", 15, 0, 600);
    static final ModConfigSpec.DoubleValue WALK = B.comment("Скорость шагом (1 — быстрый шаг кота)").defineInRange("walkSpeed", 0.75, 0.2, 2);
    static final ModConfigSpec.DoubleValue HURRY = B.comment("Скорость, когда спешит или прячется").defineInRange("hurrySpeed", 1.15, 0.2, 3);
    static final ModConfigSpec.DoubleValue GROUND_COST = B.comment("Во сколько раз шаг по земле дороже шага по отмеченной дорожке: 3 — ради дороги делают крюк, но не втрое. 1 — всегда напрямик")
            .defineInRange("groundCost", 3.0, 1, 10);
    static final ModConfigSpec.IntValue ROUTE_STEPS = B.comment("Сколько клеток смотрит поиск маршрутов за тик на всю деревню").defineInRange("routeSteps", 150, 10, 5000);
    static final ModConfigSpec.IntValue ROUTE_CELLS = B.comment("Предел одного поиска, клеток: дальше — идёт напрямик, как получится").defineInRange("routeCells", 12000, 500, 100000);
    static final ModConfigSpec SPEC = B.build();

    /** В тестах и до загрузки мира файла ещё нет — тогда значение по умолчанию. */
    static <T> T get(ModConfigSpec.ConfigValue<T> v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }
}
