package dev.rezus.vivacore.knowledge;

import com.mojang.serialization.Codec;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Заработанные знания с цепочкой ({@code requires}), которые ещё не пришли: ждут своих «сначала» или очереди — по одному,
 * не чаще раза в {@code knowledge.chainDelaySeconds} (docs/knowledge/part-b.md, раздел 4). По порядку, как заработаны.
 * Attachment игрока, переживает смерть и выход.
 */
public final class KnowledgeQueue {
    public static final Codec<KnowledgeQueue> CODEC = Codec.STRING.listOf().xmap(KnowledgeQueue::new, q -> List.copyOf(q.ids));

    private final Set<String> ids;

    public KnowledgeQueue() {
        this(List.of());
    }

    private KnowledgeQueue(Collection<String> ids) {
        this.ids = new LinkedHashSet<>(ids);
    }

    /** true — встало в очередь сейчас, false — уже стояло. */
    boolean add(String id) {
        return ids.add(id);
    }

    void remove(String id) {
        ids.remove(id);
    }

    public boolean has(String id) {
        return ids.contains(id);
    }

    public List<String> ids() {
        return List.copyOf(ids);
    }

    public boolean isEmpty() {
        return ids.isEmpty();
    }
}
