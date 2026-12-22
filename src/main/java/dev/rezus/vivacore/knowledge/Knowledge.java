package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.stage.Stages;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Знание — группа предметов, блоков и мобов под одним названием (заметка «07 Книга знаний»).
 * Файл: data/vivacore/knowledge/&lt;id&gt;.json, формат — docs/knowledge.md. Хранится у игрока как личная стадия
 * AStages {@link #stageKey()}. name, text и hint — ключ lang или готовый текст. Вид ({@link Kind}) и цепочки
 * ({@code requires}) — docs/knowledge/part-b.md, раздел 8. icon и feat есть только у подвига (на клиенте — только icon).
 */
public record Knowledge(String id, String name, String text, String hint, int stage, Set<Item> items, Set<Block> blocks,
                        Set<EntityType<?>> entities, List<LearnRule> learn, Kind kind, List<String> requires,
                        @javax.annotation.Nullable Item icon, @javax.annotation.Nullable Feat feat, String stageKey) {
    public static final String PREFIX = "vk_";
    public static final Component HIDDEN = Component.literal("???");

    /** Вид знания: умение запирает предметы и идёт в испытание; встреча и подвиг — нет. */
    public enum Kind {
        SKILL("skill"), ENCOUNTER("encounter"), FEAT("feat");

        private final String id;

        Kind(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        /** null — такого вида нет. */
        @javax.annotation.Nullable
        public static Kind byName(String name) {
            for (Kind k : values()) if (k.id.equals(name)) return k;
            return null;
        }
    }

    public Knowledge(String id, String name, String text, String hint, int stage, Set<Item> items, Set<Block> blocks,
                     Set<EntityType<?>> entities, List<LearnRule> learn, Kind kind, List<String> requires,
                     @javax.annotation.Nullable Item icon, @javax.annotation.Nullable Feat feat) {
        this(id, name, text, hint, stage, items, blocks, entities, learn, kind, requires, icon, feat, PREFIX + id);
    }

    Knowledge withRequires(List<String> ids) {
        return new Knowledge(id, name, text, hint, stage, items, blocks, entities, learn, kind, List.copyOf(ids), icon, feat, stageKey);
    }

    /** Умение: запирает свои предметы и блоки, считается в испытании стадии и в порогах событий. */
    public boolean skill() {
        return kind == Kind.SKILL;
    }

    public Component title() {
        return text(name);
    }

    public Component description() {
        return text(text);
    }

    public Component hintText() {
        return text(hint);
    }

    public Component stageTitle() {
        return Stages.title(stage);
    }

    private static Component text(String keyOrText) {
        return keyOrText.isEmpty() ? Component.empty() : Component.translatableWithFallback(keyOrText, keyOrText);
    }

    /** [Название] для чата: наведение — описание, клик — планшет на этом знании. */
    public Component link() {
        Component hover = text.isEmpty() ? title() : title().copy().append("\n").append(description().copy().withStyle(ChatFormatting.GRAY));
        return Component.literal("[").append(title()).append("]").withStyle(s -> s
                .withColor(ChatFormatting.AQUA)
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/viva knowledge open " + id)));
    }

    /** Даёт только староста: страницы и кристаллы такое знание не несут. */
    public boolean elderOnly() {
        return hasRule(LearnRule.Type.ELDER);
    }

    public boolean hasRule(LearnRule.Type type) {
        for (LearnRule r : learn) if (r.type() == type) return true;
        return false;
    }

    @Override
    public boolean equals(Object o) {
        return this == o;
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
