package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.stage.Stages;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * Какой стадии принадлежит предмет или блок БЕЗ знания: список {@code knowledge.itemStages} в серверном конфиге.
 * Строки «что=стадия»: id («minecraft:blaze_rod=ponimanie»), мод («create=samosoznanie») или начало id мода
 * («create*=samosoznanie»). Побеждает самое точное: id → мод → самое длинное начало → defaultStage.
 */
public final class ItemStages {
    private ItemStages() {}

    private record Parsed(List<? extends String> source, Map<String, Integer> exact, Map<String, Integer> prefix) {}

    private static volatile Parsed parsed = new Parsed(List.of(), Map.of(), Map.of());

    public static int stageOf(ResourceLocation id) {
        List<? extends String> source = VivaConfig.knowledgeItemStages();
        Parsed p = parsed;
        if (p.source() != source) parsed = p = parse(source); // конфиг перечитан — список новый
        if (p.exact().isEmpty() && p.prefix().isEmpty()) return VivaConfig.knowledgeDefaultStage();
        Integer s = p.exact().get(id.toString());
        if (s == null) s = p.exact().get(id.getNamespace());
        if (s != null) return s;
        int best = -1, stage = VivaConfig.knowledgeDefaultStage();
        for (var e : p.prefix().entrySet()) {
            if (e.getKey().length() > best && id.getNamespace().startsWith(e.getKey())) {
                best = e.getKey().length();
                stage = e.getValue();
            }
        }
        return stage;
    }

    private static Parsed parse(List<? extends String> source) {
        Map<String, Integer> exact = new HashMap<>(), prefix = new HashMap<>();
        for (String line : source) {
            int eq = line.lastIndexOf('=');
            int stage = eq < 0 ? 0 : Stages.parse(line.substring(eq + 1).trim());
            if (stage == 0) {
                VivaCore.LOGGER.warn("Viva Core, конфиг knowledge.itemStages: строка «{}» не понята (нужно «id или мод=стадия»)", line);
                continue;
            }
            String key = line.substring(0, eq).trim();
            if (key.endsWith("*")) prefix.put(key.substring(0, key.length() - 1), stage);
            else exact.put(key, stage);
        }
        return new Parsed(source, exact, prefix);
    }
}
