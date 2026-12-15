package dev.rezus.vivacore.events;

import javax.annotation.Nullable;
import net.minecraft.world.BossEvent;

/** Виды ивентов. Новый вид — строка здесь, класс {@link EventLogic}, ветка в {@link EventCommands} и тексты в lang. */
public enum EventKind {
    ZOMBIE("zombie", BossEvent.BossBarColor.GREEN, new ZombieEvent()),
    RAID("raid", BossEvent.BossBarColor.RED, new RaidEvent()),
    BOSS("boss", BossEvent.BossBarColor.PURPLE, new BossHuntEvent()),
    BLOODMOON("bloodmoon", BossEvent.BossBarColor.RED, new BloodMoonEvent()),
    SPRING("spring", BossEvent.BossBarColor.YELLOW, new SpringEvent());

    public final String id;
    public final BossEvent.BossBarColor color;
    public final EventLogic logic;

    EventKind(String id, BossEvent.BossBarColor color, EventLogic logic) {
        this.id = id;
        this.color = color;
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
