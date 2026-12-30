package dev.rezus.vivacore.zhiva;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Что Жива этому игроку уже говорила (attachment vivacore:zhiva_memory): реплики «один раз» из {@link ZhivaStory}. Только на
 * сервере. Неизменяемая запись.
 *
 * @param said     сказанное: ключи без {@code vivacore.zhiva.}
 * @param lastSeen когда игрок был в игре в последний раз, мс (настоящее время); 0 — ещё не был
 * @param quietDay игровой день последней реплики о тишине
 */
public record ZhivaMemory(Set<String> said, long lastSeen, long quietDay) {
    public static final ZhivaMemory EMPTY = new ZhivaMemory(Set.of(), 0, 0);

    public static final Codec<ZhivaMemory> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf).optionalFieldOf("said", Set.of()).forGetter(ZhivaMemory::said),
            Codec.LONG.optionalFieldOf("last_seen", 0L).forGetter(ZhivaMemory::lastSeen),
            Codec.LONG.optionalFieldOf("quiet_day", 0L).forGetter(ZhivaMemory::quietDay)
    ).apply(i, ZhivaMemory::new));

    public ZhivaMemory with(String key) {
        Set<String> next = new HashSet<>(said);
        next.add(key);
        return new ZhivaMemory(Set.copyOf(next), lastSeen, quietDay);
    }

    public ZhivaMemory without(String... keys) {
        Set<String> next = new HashSet<>(said);
        for (String key : keys) next.remove(key);
        return new ZhivaMemory(Set.copyOf(next), lastSeen, quietDay);
    }

    public ZhivaMemory withSeen(long millis) {
        return new ZhivaMemory(said, millis, quietDay);
    }

    public ZhivaMemory withQuietDay(long day) {
        return new ZhivaMemory(said, lastSeen, day);
    }
}
