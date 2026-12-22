package dev.rezus.vivacore.journal;

import com.mojang.serialization.Codec;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Открытые записи журнала игрока (attachment vivacore:journal): только на сервере, клиенту — вместе с экраном. */
public record JournalData(Set<String> ids) {
    public static final JournalData EMPTY = new JournalData(Set.of());
    public static final Codec<JournalData> CODEC = Codec.STRING.listOf().xmap(l -> new JournalData(Set.copyOf(l)), d -> List.copyOf(d.ids));

    public JournalData with(String id) {
        Set<String> copy = new LinkedHashSet<>(ids);
        copy.add(id);
        return new JournalData(Set.copyOf(copy));
    }
}
