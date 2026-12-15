package dev.rezus.vivacore.events;

import javax.annotation.Nullable;

/** Виды ивентов. Новый вид — строка здесь, класс {@link EventLogic}, ветка в {@link EventCommands} и тексты в lang. */
public enum EventKind {
    ZOMBIE("zombie", new ZombieEvent()),
    RAID("raid", new RaidEvent()),
    BOSS("boss", new BossHuntEvent()),
    BLOODMOON("bloodmoon", new BloodMoonEvent()),
    SPRING("spring", new SpringEvent());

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

    /** Не могут идти вместе: «Весна Живы» убирает враждебный спавн, а эти два ивента на нём держатся. */
    public boolean conflictsWith(EventKind other) {
        return (this == SPRING && (other == ZOMBIE || other == BLOODMOON)) || (other == SPRING && (this == ZOMBIE || this == BLOODMOON));
    }
}
