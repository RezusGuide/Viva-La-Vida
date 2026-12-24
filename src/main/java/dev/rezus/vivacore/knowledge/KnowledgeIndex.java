package dev.rezus.vivacore.knowledge;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Неизменяемый индекс знаний: «предмет → знания» за одно обращение, сколько бы знаний ни было (AStages перебирает все
 * ограничения на каждую проверку — docs/astages-recon.md, тест 11). На сервере и на клиенте — свой экземпляр.
 */
public final class KnowledgeIndex {
    public static final KnowledgeIndex EMPTY = new KnowledgeIndex(List.of());

    private final Map<String, Knowledge> byId = new TreeMap<>();
    // только умения: встреча и подвиг ничего не запирают
    private final Map<Item, List<Knowledge>> byItem = new IdentityHashMap<>();
    private final Map<Block, List<Knowledge>> byBlock = new IdentityHashMap<>();
    // все виды: о чём предмет или блок рассказывает
    private final Map<Item, List<Knowledge>> aboutItem = new IdentityHashMap<>();
    private final Map<Block, List<Knowledge>> aboutBlock = new IdentityHashMap<>();
    private final Map<EntityType<?>, List<Knowledge>> byEntity = new IdentityHashMap<>();
    private final List<Knowledge> feats;
    // способы изучения
    private final Map<Item, List<Knowledge>> pickupItem = new IdentityHashMap<>();
    private final Map<Block, List<Knowledge>> pickupBlock = new IdentityHashMap<>();
    private final Map<Block, List<Knowledge>> lookBlock = new IdentityHashMap<>();
    private final Map<EntityType<?>, List<Knowledge>> lookEntity = new IdentityHashMap<>();
    private final Map<Item, List<Knowledge>> lookPlayer = new IdentityHashMap<>();

    public KnowledgeIndex(Collection<Knowledge> all) {
        feats = all.stream().filter(k -> k.feat() != null).toList();
        for (Knowledge k : all) {
            byId.put(k.id(), k);
            for (Item i : k.items()) {
                put(aboutItem, i, k);
                if (k.skill()) put(byItem, i, k);
            }
            for (Block b : k.blocks()) {
                put(aboutBlock, b, k);
                if (k.skill()) put(byBlock, b, k);
            }
            for (EntityType<?> e : k.entities()) put(byEntity, e, k);
            for (LearnRule r : k.learn()) {
                switch (r.type()) {
                    case PICKUP -> {
                        for (Item i : k.items()) if (r.accepts(BuiltInRegistries.ITEM.getKey(i))) put(pickupItem, i, k);
                        for (Block b : k.blocks()) if (r.accepts(BuiltInRegistries.BLOCK.getKey(b))) put(pickupBlock, b, k);
                    }
                    case LOOK -> {
                        for (Block b : k.blocks()) if (r.accepts(BuiltInRegistries.BLOCK.getKey(b))) put(lookBlock, b, k);
                        for (EntityType<?> e : k.entities()) if (r.accepts(BuiltInRegistries.ENTITY_TYPE.getKey(e))) put(lookEntity, e, k);
                    }
                    case LOOK_PLAYER -> {
                        for (Item i : k.items()) if (r.accepts(BuiltInRegistries.ITEM.getKey(i))) put(lookPlayer, i, k);
                    }
                    case INGREDIENTS, ELDER -> { }
                }
            }
        }
    }

    /** Подвиги с целью (на клиенте целей нет — пусто). */
    public List<Knowledge> feats() {
        return feats;
    }

    private static <K> void put(Map<K, List<Knowledge>> map, K key, Knowledge k) {
        List<Knowledge> l = map.computeIfAbsent(key, x -> new ArrayList<>(1));
        if (!l.contains(k)) l.add(k);
    }

    private static <K> List<Knowledge> list(Map<K, List<Knowledge>> map, K key) {
        List<Knowledge> l = map.get(key);
        return l == null ? List.of() : l;
    }

    @Nullable
    public Knowledge get(String id) {
        return byId.get(id);
    }

    /** По алфавиту id. */
    public Collection<Knowledge> all() {
        return Collections.unmodifiableCollection(byId.values());
    }

    /** Что показывает Летопись: все, кроме знаний закрытого рая. */
    public List<Knowledge> shown() {
        return byId.values().stream().filter(k -> !dev.rezus.vivacore.compat.AetherGate.unreachable(k.id())).toList();
    }

    public List<Knowledge> ofStage(int stage) {
        return shown().stream().filter(k -> k.stage() == stage).toList();
    }

    /** Умения стадии — только они идут в испытание, в пороги событий и на страницы. Умения закрытого рая не считаются. */
    public List<Knowledge> skillsOf(int stage) {
        return ofStage(stage).stream().filter(Knowledge::skill).toList();
    }

    /** Что запирает предмет (умения). */
    public List<Knowledge> of(Item item) { return list(byItem, item); }
    public List<Knowledge> of(Block block) { return list(byBlock, block); }
    /** Знания любого вида, в которые входит предмет: запись в кристалл, стадия добычи. */
    public List<Knowledge> about(Item item) { return list(aboutItem, item); }
    public List<Knowledge> about(Block block) { return list(aboutBlock, block); }
    /** Знания о мобе: и умения, и встречи — до изучения он «???». */
    public List<Knowledge> of(EntityType<?> type) { return list(byEntity, type); }
    public List<Knowledge> byPickup(Item item) { return list(pickupItem, item); }
    public List<Knowledge> byPickup(Block block) { return list(pickupBlock, block); }
    public List<Knowledge> byLook(Block block) { return list(lookBlock, block); }
    public List<Knowledge> byLook(EntityType<?> type) { return list(lookEntity, type); }
    public List<Knowledge> byLookPlayer(Item item) { return list(lookPlayer, item); }

    /** Предметы, входящие больше чем в одно знание (для предупреждения в лог). */
    Map<Item, List<Knowledge>> duplicates() {
        Map<Item, List<Knowledge>> out = new LinkedHashMap<>();
        byItem.forEach((i, l) -> { if (l.size() > 1) out.put(i, l); });
        return out;
    }
}
