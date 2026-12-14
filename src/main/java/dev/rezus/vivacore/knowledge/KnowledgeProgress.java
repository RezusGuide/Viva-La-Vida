package dev.rezus.vivacore.knowledge;

import com.mojang.serialization.Codec;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * Какие предметы хоть раз побывали в инвентаре игрока — для «найдено 2 из 3». Храним id всех предметов, а не только
 * ингредиентов: новое знание, добавленное позже, сразу учтёт старые находки. Attachment игрока, переживает смерть.
 */
public final class KnowledgeProgress {
    public static final Codec<KnowledgeProgress> CODEC = ResourceLocation.CODEC.listOf()
            .xmap(KnowledgeProgress::new, p -> List.copyOf(p.seen));

    private final Set<ResourceLocation> seen;

    public KnowledgeProgress() {
        this(List.of());
    }

    private KnowledgeProgress(Collection<ResourceLocation> seen) {
        this.seen = new HashSet<>(seen);
    }

    /** true — предмет увиден впервые. */
    public boolean add(Item item) {
        return seen.add(BuiltInRegistries.ITEM.getKey(item));
    }

    public boolean has(Item item) {
        return seen.contains(BuiltInRegistries.ITEM.getKey(item));
    }

    public int size() {
        return seen.size();
    }
}
