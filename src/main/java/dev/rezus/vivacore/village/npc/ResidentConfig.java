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
    static final ModConfigSpec.IntValue HOME_REPUTATION = B.comment("Отметить свой дом (/viva village home) можно с такой репутации").defineInRange("homeReputation", 45, 0, 100);
    static final ModConfigSpec.IntValue HOME_DISTANCE = B.comment("Дом игрока — не дальше стольких блоков от деревни").defineInRange("homeDistance", 100, 0, 512);
    static final ModConfigSpec.IntValue HOME_CELLS = B.comment("Самый большой дом игрока, пустых клеток внутри (с мастерской). Больше — считаем, что дом не закрыт. Прежний ключ homeCells (4000) больше не читается")
            .defineInRange("homeVolume", 16000, 50, 100000);
    static final ModConfigSpec.IntValue DANGER_MARGIN = B.comment("С каким запасом житель обходит опасное (тег vivacore:resident_danger, движущиеся машины Create), блоков")
            .defineInRange("dangerMargin", 1, 0, 3);
    static final ModConfigSpec.ConfigValue<List<? extends String>> KEEP_OUT = B.comment("Табличка с этими словами у двери, калитки или люка — житель туда не ходит (регистр не важен)")
            .defineListAllowEmpty("keepOutWords", List.of("не входить", "не входи", "вход запрещён", "keep out", "no entry", "do not enter"), () -> "", o -> o instanceof String);
    static final ModConfigSpec.ConfigValue<List<? extends Integer>> FRIEND_HEARTS = B.comment("Дружба с жителем (Р3): сколько очков нужно на 1, 2, 3, 4 и 5 сердец")
            .defineList("friendHearts", List.of(2, 6, 12, 22, 36), () -> 1, o -> o instanceof Integer i && i >= 0);
    static final ModConfigSpec.IntValue FRIEND_GIFT = B.comment("Очков дружбы за подарок (раз в день)").defineInRange("friendGift", 1, 0, 100);
    static final ModConfigSpec.IntValue FRIEND_LOVE = B.comment("Очков дружбы за любимый подарок").defineInRange("friendLove", 2, 0, 100);
    static final ModConfigSpec.IntValue FRIEND_ORDER = B.comment("Очков дружбы за сданную просьбу этого жителя").defineInRange("friendOrder", 1, 0, 100);
    static final ModConfigSpec.IntValue BUBBLE_RADIUS = B.comment("Облачко у места (Р3): игрок ближе стольких блоков к зданию, житель — к игроку").defineInRange("bubbleRadius", 8, 1, 32);
    static final ModConfigSpec.IntValue BUBBLE_PLACE_PAUSE = B.comment("Облачко у места: пауза для этого места и игрока, секунд").defineInRange("bubblePlacePause", 300, 0, 86400);
    static final ModConfigSpec.IntValue BUBBLE_RESIDENT_PAUSE = B.comment("Облачко: житель молчит после фразы, секунд (чувства — без паузы)").defineInRange("bubbleResidentPause", 60, 0, 3600);
    static final ModConfigSpec.BooleanValue VISITS = B.comment("Жители ходят в гости к игрокам").define("visits", true);
    static final ModConfigSpec.IntValue VISIT_REPUTATION = B.comment("В гости ходят к игрокам с такой репутацией").defineInRange("visitReputation", 30, 0, 100);
    static final ModConfigSpec.IntValue VISIT_FROM = B.comment("С какого часа ходят в гости").defineInRange("visitFrom", 10, 0, 23);
    static final ModConfigSpec.IntValue VISIT_TO = B.comment("До какого часа ходят в гости").defineInRange("visitTo", 18, 1, 24);
    static final ModConfigSpec.IntValue VISIT_DAYS = B.comment("К одному дому — не чаще, чем раз в столько игровых дней").defineInRange("visitDays", 2, 0, 100);
    static final ModConfigSpec.DoubleValue VISIT_CHANCE = B.comment("Шанс, что личное дело жителя станет визитом, если всё сходится").defineInRange("visitChance", 0.5, 0, 1);
    static final ModConfigSpec.IntValue KNOCK_EVERY = B.comment("Стучит снова через столько секунд").defineInRange("knockEvery", 8, 2, 60);
    static final ModConfigSpec.IntValue KNOCK_WAIT = B.comment("Ждёт у двери столько секунд, потом уходит").defineInRange("knockWait", 25, 5, 300);
    static final ModConfigSpec.IntValue VISIT_MIN = B.comment("Сколько секунд самое меньшее сидит в гостях").defineInRange("visitMinSeconds", 60, 5, 600);
    static final ModConfigSpec.IntValue VISIT_MAX = B.comment("Сколько секунд самое большее сидит в гостях").defineInRange("visitMaxSeconds", 90, 5, 600);
    public static final ModConfigSpec.IntValue THEFT_HOUSE = B.comment("Минус репутации за сундук или бочку, обкраденные в доме, таверне или лавке деревни").defineInRange("theftHouse", 5, 0, 1000);
    static final ModConfigSpec.IntValue THEFT_BANK = B.comment("Минус репутации за кражу из сундука банка").defineInRange("theftBank", 75, 0, 1000);
    static final ModConfigSpec.IntValue THEFT_FREEZE = B.comment("После кражи из банка репутация не растёт столько игровых дней").defineInRange("theftFreezeDays", 10, 0, 365);
    // Р1, стройки деревни. Здание — строка «id|тип|стадия|заказ;заказ;заказ|кто говорит о беде»; заказ — «предмет или #тег*сколько*шпор»,
    // по одному на каждый день беды (запасы есть, кончаются, кончились). Тип — tavern, shop, bank, library, barn, house, sight, other
    public static final ModConfigSpec.ConfigValue<List<? extends String>> BUILDINGS = B.comment(
            "Стройки деревни (Р1): «id|тип|стадия|заказ;заказ;заказ|жители с фразой о беде|без чего не открыть». Заказ — «предмет или #тег*сколько*шпор»; "
                    + "без чего не открыть — seat, cook, bed, chest, books, stall, hay, light через запятую. Порядок — порядок просьб старосты")
            .defineList("buildings", List.of("tavern|tavern|2|minecraft:bread*8*6;minecraft:cooked_cod*8*8;minecraft:baked_potato*12*10|fisher,grumbler,counter,gardener|seat,cook",
                            "barn|barn|2|minecraft:barrel*6*6;#c:seeds*32*8;minecraft:carrot*24*10|gardener,grumbler,trader,counter|hay,chest",
                            "library|library|2|minecraft:string*16*6;minecraft:paper*24*8;minecraft:book*6*10|reader,counter,painter,grumbler|books,seat",
                            "bank|bank|2|minecraft:chest*6*6;minecraft:iron_ingot*12*8;minecraft:leather*8*10|counter,trader,fisher,grumbler|chest",
                            "shop|shop|2|#minecraft:wool*16*6;#minecraft:planks*48*8;minecraft:torch*48*10|trader,painter,counter,gardener|stall"),
                    () -> "", o -> o instanceof String s && dev.rezus.vivacore.village.Building.parse(s) != null);
    // что здания дают игрокам после печати (Р4)
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TAVERN_DISHES = B.comment(
            "Таверна: блюда дня по кругу, «id|эффект|уровень|секунд»; название — lang vivacore.dish.<id>")
            .defineListAllowEmpty("tavernDishes", List.of("fish_soup|minecraft:water_breathing|1|300", "garden_stew|minecraft:haste|1|300",
                    "berry_pie|minecraft:night_vision|1|300", "pepper_soup|minecraft:speed|1|300", "pumpkin_porridge|minecraft:absorption|1|300"),
                    () -> "", o -> o instanceof String s && s.split("\\|").length == 4);
    public static final ModConfigSpec.IntValue DISH_FOOD = B.comment("Таверна: сколько сытости даёт блюдо дня").defineInRange("tavernDishFood", 8, 0, 20);
    public static final ModConfigSpec.IntValue BANK_ROWS = B.comment("Банк: рядов по 9 мест в ячейке игрока").defineInRange("bankRows", 3, 1, 6);
    public static final ModConfigSpec.IntValue LIBRARY_DAYS = B.comment("Библиотека: страница знания раз в столько игровых дней").defineInRange("libraryDays", 7, 1, 365);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> BARN_TRADE = B.comment(
            "Амбар: семена и скупка урожая. Строка как в shop.entries: режим|предмет|штук|шпор|сделок в день; скупка (buy) — в общем дневном лимите монет за заказы")
            .defineListAllowEmpty("barnTrade", List.of("sell|minecraft:wheat_seeds|16|2|4", "sell|minecraft:beetroot_seeds|8|2|4", "sell|minecraft:carrot|4|2|4",
                    "sell|minecraft:potato|4|2|4", "sell|minecraft:pumpkin_seeds|4|3|2", "sell|minecraft:melon_seeds|4|3|2", "sell|farmersdelight:cabbage_seeds|4|3|2",
                    "sell|farmersdelight:tomato_seeds|4|3|2", "sell|farmersdelight:onion|4|3|2",
                    "buy|minecraft:wheat|32|4|1", "buy|minecraft:carrot|32|4|1", "buy|minecraft:potato|32|4|1", "buy|minecraft:beetroot|32|4|1",
                    "buy|minecraft:pumpkin|16|4|1", "buy|minecraft:melon_slice|64|4|1"),
                    () -> "", o -> o instanceof String s && dev.rezus.vivacore.shop.ShopEntry.parse(s) != null);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> SHOP_MORE = B.comment("Лавка: товары, которые добавятся к shop.entries, когда её построят. Строка та же")
            .defineListAllowEmpty("shopMore", List.of("sell|minecraft:glass|32|6|4", "sell|minecraft:lantern|8|16|4", "sell|minecraft:white_wool|16|12|4",
                    "sell|minecraft:string|16|7|4", "sell|minecraft:leather|8|11|2", "sell|minecraft:honey_bottle|4|16|2", "sell|minecraft:redstone|32|10|2",
                    "sell|minecraft:slime_ball|8|12|2"),
                    () -> "", o -> o instanceof String s && dev.rezus.vivacore.shop.ShopEntry.parse(s) != null);
    public static final ModConfigSpec.IntValue BUILD_STORES = B.comment("Сколько игровых дней стройки хватает запасов: потом на доске срочные заказы").defineInRange("buildStoresDays", 1, 0, 30);
    public static final ModConfigSpec.IntValue BUILD_ORDERS = B.comment("Сколько срочных заказов всего сдают за одну стройку (все игроки вместе): потом они пропадают").defineInRange("buildOrders", 12, 0, 500);
    public static final ModConfigSpec.IntValue BUILD_SIZE = B.comment("Самый большой участок стройки по стороне, блоков").defineInRange("buildPlotSize", 48, 5, 160);
    public static final ModConfigSpec.IntValue BUILD_NEAR = B.comment("Участок — на месте старого здания или не дальше стольких блоков от него").defineInRange("buildPlotNear", 16, 0, 128);
    public static final ModConfigSpec.IntValue BUILD_BLOCKS = B.comment("Староста откроет здание, когда на участке столько новых блоков").defineInRange("buildBlocks", 80, 0, 100000);
    public static final ModConfigSpec.IntValue BUILD_ROOF = B.comment("И столько столбцов под крышей (над полом не меньше двух блоков воздуха)").defineInRange("buildRoof", 12, 0, 10000);
    public static final ModConfigSpec.IntValue BUILD_HEIGHT = B.comment("Участок захватывает столько блоков вверх от верхнего колышка").defineInRange("buildPlotHeight", 24, 4, 128);
    public static final ModConfigSpec.IntValue BUILD_GRACE = B.comment("Сколько игровых дней после печати строители (начавший и те, кто в бумаге) правят здание без штрафа").defineInRange("buildGraceDays", 3, 0, 100);
    public static final ModConfigSpec.IntValue BUILD_STALLED = B.comment("Столько игровых дней без новых блоков — стройка стоит: операторам придёт сообщение, а убрать нетронутые колышки сможет любой. 0 — не следить").defineInRange("buildStalledDays", 3, 0, 100);
    public static final ModConfigSpec.IntValue BUILD_AGAIN = B.comment("Принятое здание можно перестроить через столько игровых дней после печати (очков роста и срочных заказов нет)").defineInRange("buildAgainDays", 7, 0, 1000);
    public static final ModConfigSpec.IntValue BUILD_SLOPE = B.comment("Самая большая разница высот между колышками, блоков").defineInRange("buildPlotSlope", 8, 0, 128);
    public static final ModConfigSpec.IntValue BUILD_SPAWN = B.comment("Участок не ближе стольких блоков к точке возрождения").defineInRange("buildPlotSpawn", 4, 0, 64);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> LEVELS = B.comment(
            "Уровни деревни (Р6), до пяти: очков роста|строить можно на столько блоков от старой границы|жителей помещается (со старостой)|заказов в день сверх orders.perDay.",
            "Пятый уровень ждёт ещё и готового «Пускового комплекса»")
            .defineListAllowEmpty("villageLevels", List.of("0|24|9|0", "5|40|11|1", "14|64|13|1", "22|96|15|2", "30|128|15|2"),
                    () -> "", o -> o instanceof String s && dev.rezus.vivacore.village.Growth.Step.parse(s) != null);
    public static final ModConfigSpec.IntValue POINTS_RESIDENT = B.comment("Очков роста за нового жителя").defineInRange("pointsResident", 1, 0, 100);
    public static final ModConfigSpec.IntValue POINTS_HOUSE = B.comment("Очков роста за домик для жителя").defineInRange("pointsHouse", 1, 0, 100);
    public static final ModConfigSpec.IntValue POINTS_HOME = B.comment("Очков роста за одобренный дом игроков").defineInRange("pointsHome", 2, 0, 100);
    public static final ModConfigSpec.IntValue POINTS_BUILDING = B.comment("Очков роста за здание деревни").defineInRange("pointsBuilding", 3, 0, 100);
    public static final ModConfigSpec.IntValue STRIP = B.comment("Полоса вокруг принятой постройки, которая входит в деревню вместе с ней, блоков").defineInRange("villageStrip", 8, 0, 32);
    public static final ModConfigSpec.IntValue LEVEL_TALK = B.comment("Сколько игровых дней жители говорят о новом уровне деревни").defineInRange("levelTalkDays", 3, 0, 100);
    public static final ModConfigSpec.IntValue MOVE_HEARTS = B.comment("Р5: сколько сердец дружбы нужно, чтобы житель согласился переехать к игроку")
            .defineInRange("moveHearts", 3, 0, 5);
    public static final ModConfigSpec.IntValue MOVE_EVENING = B.comment("Р5: с какого времени суток (тики, 12000 — закат) житель переезжает, если позвали или попросили съехать")
            .defineInRange("moveEvening", 12000, 0, 23999);
    public static final ModConfigSpec.IntValue NEWCOMERS_MORNING = B.comment("Р5: сколько новичков приходит за одно утро, если свободных домиков несколько")
            .defineInRange("newcomersPerMorning", 1, 0, 10);
    public static final ModConfigSpec.IntValue NEWCOMER_SUNRISE = B.comment("Р5: новичок приходит на восходе — в первые столько тиков суток (с запасом на ускоренную ночь)")
            .defineInRange("newcomerSunrise", 2400, 20, 12000);
    public static final ModConfigSpec.BooleanValue SMITH = B.comment("Кузнец: ждёт за деревней, просит кузню и собирает листы с идеями оружия. Нет — его в мире нет, листы сохраняются")
            .define("smith", true);
    static final ModConfigSpec.IntValue SMITH_NEAR = B.comment("Кузнец сидит не ближе стольких блоков от границы деревни").defineInRange("smithNear", 100, 16, 1000);
    static final ModConfigSpec.IntValue SMITH_FAR = B.comment("И не дальше стольких").defineInRange("smithFar", 200, 32, 2000);
    static final ModConfigSpec SPEC = B.build();

    /** В тестах и до загрузки мира файла ещё нет — тогда значение по умолчанию. */
    public static <T> T get(ModConfigSpec.ConfigValue<T> v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }
}
