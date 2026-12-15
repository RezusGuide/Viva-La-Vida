package dev.rezus.vivacore.knowledge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;

/**
 * Планшет игрока (attachment vivacore:tablet). Неизменяемая запись, хранится только на сервере: другим игрокам не
 * отправляется никогда, самому игроку — вместе с экраном.
 *
 * @param given      предмет выдан при первом входе (до 15.12.2026; теперь не выдаётся — Летопись открывается клавишей)
 * @param maskFallen анимация «маска спадает» уже показана
 * @param notes      личные заметки: id знания → текст
 */
public record TabletData(boolean given, boolean maskFallen, Map<String, String> notes) {
    public static final TabletData DEFAULT = new TabletData(false, false, Map.of());

    public static final Codec<TabletData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("given", false).forGetter(TabletData::given),
            Codec.BOOL.optionalFieldOf("mask_fallen", false).forGetter(TabletData::maskFallen),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("notes", Map.of()).forGetter(TabletData::notes)
    ).apply(i, TabletData::new));

    public TabletData withGiven() {
        return new TabletData(true, maskFallen, notes);
    }

    public TabletData withMaskFallen(boolean fallen) {
        return new TabletData(given, fallen, notes);
    }

    /** Пустой текст — убрать заметку. */
    public TabletData withNote(String id, String text) {
        Map<String, String> copy = new HashMap<>(notes);
        if (text.isEmpty()) copy.remove(id);
        else copy.put(id, text);
        return new TabletData(given, maskFallen, Map.copyOf(copy));
    }
}
