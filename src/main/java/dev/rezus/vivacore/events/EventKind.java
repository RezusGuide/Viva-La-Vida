package dev.rezus.vivacore.events;

import javax.annotation.Nullable;

/** Виды ивентов. Новый вид — строка здесь, класс {@link EventLogic}, ветка в {@link EventCommands} и тексты в lang. */
public enum EventKind {
    ZOMBIE("zombie", new ZombieEvent()),
    RAID("raid", new RaidEvent()),
    BOSS("boss", new BossHuntEvent()),
    BLOODMOON("bloodmoon", new BloodMoonEvent()),
    SPRING("spring", new SpringEvent()),
    // задача 22
    NUKE("nuke", new NukeEvent()),
    OUTBREAK("outbreak", new OutbreakEvent()),
    NOTICED("noticed", new NoticedEvent()),
    METEOR("meteor", new MeteorEvent()),
    FULLMOON("fullmoon", new FullMoonEvent()),
    WEATHER("weather", new WeatherEvent()),
    MARAUDERS("marauders", new MarauderEvent()),
    NEWYEAR("newyear", new NewYearEvent()),
    /** Заражённые машины после отмены ОРИОНа — первый шаг {@link Defence}, сам по себе не запускается. */
    DEFENCE("defence", new DefenceEvent());

    public final String id;
    public final EventLogic logic;

    EventKind(String id, EventLogic logic) {
        this.id = id;
        this.logic = logic;
    }

    @Nullable
    public static EventKind byId(String id) {
        for (EventKind k : values()) if (k.id.equals(id)) return k;
        return null;
    }

    /** Не могут идти вместе: «Весна Живы» убирает враждебный спавн, а зомби, луны и вспышка на нём держатся. */
    public boolean conflictsWith(EventKind other) {
        return (this == SPRING && hostile(other)) || (other == SPRING && hostile(this));
    }

    private static boolean hostile(EventKind k) {
        return k == ZOMBIE || k == BLOODMOON || k == FULLMOON || k == OUTBREAK;
    }
}
