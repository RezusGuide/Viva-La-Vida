package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.stage.Stages;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/**
 * Какой стадии принадлежит предмет или блок БЕЗ знания: список {@code knowledge.itemStages} в серверном конфиге и стадия
 * по рецепту ({@link RecipeStages}). Строки «что=стадия»: id («minecraft:blaze_rod=ponimanie»), мод
 * («create=samosoznanie») или начало id мода («create*=samosoznanie»). Точная строка id решает сама; иначе стадия —
 * позднейшая из строки мода (самое длинное совпадение → defaultStage) и стадии по рецепту. Тест 12, задача 18.
 */
public final class ItemStages {
    private ItemStages() {}

    private record Parsed(List<? extends String> source, Map<String, Integer> exact, Map<String, Integer> prefix) {}

    private static volatile Parsed parsed = new Parsed(List.of(), Map.of(), Map.of());

    private static Parsed parsed() {
        List<? extends String> source = VivaConfig.knowledgeItemStages();
        Parsed p = parsed;
        if (p.source() != source) parsed = p = parse(source); // конфиг перечитан — список новый
        return p;
    }

    /** Стадия предмета без знания: строка id, иначе позднейшая из строки мода и стадии по рецепту. */
    public static int stageOf(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        int config = configStage(id);
        if (hasExact(id)) return config;
        RecipeStages.Entry e = RecipeStages.of(item);
        return e == null ? config : Math.max(config, e.stage());
    }

    /** С какой стадии предмет можно использовать: самое раннее знание о нём, а без знаний — {@link #stageOf(Item)}. */
    public static int openFrom(net.minecraft.server.MinecraftServer server, Item item) {
        var list = KnowledgeManager.index(server).of(item);
        return list.isEmpty() ? stageOf(item) : list.stream().mapToInt(Knowledge::stage).min().orElse(1);
    }

    /** Блок — по своему предмету (стадия по рецепту есть только у предметов), блок без предмета — по id. */
    public static int stageOf(Block block) {
        Item item = block.asItem();
        return item == Items.AIR ? configStage(BuiltInRegistries.BLOCK.getKey(block)) : stageOf(item);
    }

    /** Только конфиг: точная строка → строка мода → самое длинное начало → defaultStage. */
    public static int configStage(ResourceLocation id) {
        Integer s = parsed().exact().get(id.toString());
        return s != null ? s : lineStage(id.getNamespace());
    }

    public static boolean hasExact(ResourceLocation id) {
        return parsed().exact().containsKey(id.toString());
    }

    /** Строка мода: «мод=стадия», иначе самое длинное «начало*=стадия», иначе defaultStage. */
    public static int lineStage(String namespace) {
        Parsed p = parsed();
        Integer s = p.exact().get(namespace);
        if (s != null) return s;
        int best = -1, stage = VivaConfig.knowledgeDefaultStage();
        for (var e : p.prefix().entrySet()) {
            if (e.getKey().length() > best && namespace.startsWith(e.getKey())) {
                best = e.getKey().length();
                stage = e.getValue();
            }
        }
        return stage;
    }

    /** Откуда стадия — для /viva admin knowledge dump. */
    public static String sourceOf(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        Parsed p = parsed();
        if (p.exact().containsKey(id.toString())) return "config:" + id;
        RecipeStages.Entry e = RecipeStages.of(item);
        int line = lineStage(id.getNamespace());
        if (e != null && e.stage() > line) return "recipe:" + e.source();
        if (p.exact().containsKey(id.getNamespace())) return "config:" + id.getNamespace();
        String best = null;
        for (String k : p.prefix().keySet()) {
            if (id.getNamespace().startsWith(k) && (best == null || k.length() > best.length())) best = k;
        }
        return best != null ? "config:" + best + "*" : "default";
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
