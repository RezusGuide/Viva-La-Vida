package dev.rezus.vivacore.knowledge;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.stage.Stages;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Читает data/vivacore/knowledge/*.json (старт сервера и /reload). Теги в момент чтения ещё не готовы, поэтому здесь —
 * только JSON, а разбор id и тегов — {@link #resolve}. Ошибка в файле — WARN с именем файла, остальные работают.
 */
public final class KnowledgeLoader extends SimpleJsonResourceReloadListener {
    public static final String DIR = "knowledge";
    private Map<String, JsonElement> raw = Map.of();

    public KnowledgeLoader() {
        super(new Gson(), DIR);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<String, JsonElement> m = new TreeMap<>();
        // у других модов может быть своя папка knowledge — читаем только нашу
        files.forEach((id, json) -> { if (id.getNamespace().equals(VivaCore.MOD_ID)) m.put(id.getPath(), json); });
        raw = m;
        KnowledgeManager.markDirty();
    }

    /** Разбор всех прочитанных файлов. Вызывать, когда теги загружены. */
    KnowledgeIndex resolve() {
        List<Knowledge> out = new ArrayList<>();
        SKIPPED.set(0);
        Set<String> absent = new java.util.HashSet<>();
        raw.forEach((id, json) -> {
            try {
                out.add(parse(id, json));
            } catch (AbsentMod e) {
                absent.add(id);
            } catch (JsonParseException | IllegalArgumentException e) {
                warn(id, "файл пропущен: " + e.getMessage());
            }
        });
        if (!absent.isEmpty() || SKIPPED.get() > 0) {
            VivaCore.LOGGER.info("Viva Core: знаний из модов, которых нет, — {}; предметов таких модов в других знаниях — {}",
                    absent.size(), SKIPPED.get());
        }
        KnowledgeIndex index = new KnowledgeIndex(checkChains(out, absent));
        index.duplicates().forEach((item, list) -> VivaCore.LOGGER.warn(
                "Viva Core, знания: предмет {} входит сразу в несколько знаний: {} — хватит любого из них",
                BuiltInRegistries.ITEM.getKey(item), list.stream().map(Knowledge::id).toList()));
        return index;
    }

    /**
     * Цепочки без тупиков: ссылка на знание, которого нет, на будущую стадию или по кругу заперла бы знание навсегда — такую
     * убираем. Знание из мода, которого нет в сборке ({@code absent}), — без предупреждения. Открыт для тестов.
     */
    static List<Knowledge> checkChains(List<Knowledge> all, Set<String> absent) {
        Map<String, Knowledge> byId = new LinkedHashMap<>();
        for (Knowledge k : all) byId.put(k.id(), k);
        for (Knowledge k : all) {
            if (k.requires().isEmpty()) continue;
            List<String> good = new ArrayList<>();
            for (String id : k.requires()) {
                Knowledge r = byId.get(id);
                if (r == null) {
                    if (!absent.contains(id)) warn(k.id(), "requires: нет знания «" + id + "» — не ждём его");
                } else if (r.stage() > k.stage()) {
                    warn(k.id(), "requires: «" + id + "» — с более поздней стадии, не ждём его");
                } else if (id.equals(k.id()) || needs(r, k.id(), byId, new java.util.HashSet<>())) {
                    warn(k.id(), "requires: «" + id + "» и это знание ждут друг друга — не ждём его");
                } else {
                    good.add(id);
                }
            }
            if (good.size() != k.requires().size()) byId.put(k.id(), k.withRequires(good));
        }
        return new ArrayList<>(byId.values());
    }

    /** Ждёт ли знание from (само или через другие) знание target. */
    private static boolean needs(Knowledge from, String target, Map<String, Knowledge> byId, Set<String> seen) {
        for (String id : from.requires()) {
            if (id.equals(target)) return true;
            Knowledge next = byId.get(id);
            if (next != null && seen.add(id) && needs(next, target, byId, seen)) return true;
        }
        return false;
    }

    /** Один файл. Открыт для тестов. */
    static Knowledge parse(String id, JsonElement element) {
        JsonObject o = GsonHelper.convertToJsonObject(element, "knowledge");
        String stageName = GsonHelper.getAsString(o, "stage");
        int stage = Stages.parse(stageName);
        if (stage == 0) throw new JsonParseException("неизвестная стадия «" + stageName + "», есть: " + Stages.NAMES);

        String kindName = GsonHelper.getAsString(o, "kind", Knowledge.Kind.SKILL.id());
        Knowledge.Kind kind = Knowledge.Kind.byName(kindName);
        if (kind == null) throw new JsonParseException("неизвестный вид «" + kindName + "», есть: skill, encounter, feat");

        if (kind == Knowledge.Kind.FEAT) return feat(id, o, stage);
        Set<Item> items = ids(id, o, "items", BuiltInRegistries.ITEM);
        items.remove(Items.AIR);
        Set<Block> blocks = ids(id, o, "blocks", BuiltInRegistries.BLOCK);
        for (Item i : items) if (i instanceof BlockItem bi) blocks.add(bi.getBlock());
        blocks.remove(Blocks.AIR);
        Set<EntityType<?>> entities = ids(id, o, "entities", BuiltInRegistries.ENTITY_TYPE);
        if (items.isEmpty() && blocks.isEmpty() && entities.isEmpty()) {
            if (onlyAbsentMods(o)) throw new AbsentMod();
            warn(id, "знание пустое: ни одного существующего предмета, блока или сущности");
        }
        return new Knowledge(id, GsonHelper.getAsString(o, "name"), GsonHelper.getAsString(o, "text", ""),
                GsonHelper.getAsString(o, "hint", ""), stage, items, blocks, entities, rules(id, o), kind, requires(o), null, null);
    }

    /** Подвиг: без предметов, с иконкой и целью. Нет мода, без которого его не сделать, — подвига тоже нет. */
    private static Knowledge feat(String id, JsonObject o, int stage) {
        Feat feat = Feat.parse(GsonHelper.getAsJsonObject(o, "feat"));
        ResourceLocation icon = ResourceLocation.parse(GsonHelper.getAsString(o, "icon"));
        Set<String> mods = feat.mods();
        mods.add(icon.getNamespace());
        for (String mod : mods) if (!net.neoforged.fml.ModList.get().isLoaded(mod)) throw new AbsentMod();
        if (!BuiltInRegistries.ITEM.containsKey(icon)) warn(id, "icon: неизвестный id " + icon);
        if (feat.type() == Feat.Type.KILL || feat.type() == Feat.Type.RIDE) {
            for (String e : feat.ids()) {
                if (!BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse(e))) warn(id, "feat: неизвестная сущность " + e);
            }
        }
        if (feat.stat() != null && !BuiltInRegistries.CUSTOM_STAT.containsKey(feat.stat())) {
            throw new JsonParseException("feat: неизвестная статистика " + feat.stat());
        }
        return new Knowledge(id, GsonHelper.getAsString(o, "name"), GsonHelper.getAsString(o, "text", ""), GsonHelper.getAsString(o, "hint", ""),
                stage, Set.of(), Set.of(), Set.of(), List.of(), Knowledge.Kind.FEAT, List.of(), BuiltInRegistries.ITEM.get(icon), feat);
    }

    private static List<String> requires(JsonObject o) {
        List<String> out = new ArrayList<>();
        if (o.has("requires")) {
            for (JsonElement e : GsonHelper.getAsJsonArray(o, "requires")) out.add(GsonHelper.convertToString(e, "requires"));
        }
        return List.copyOf(out);
    }

    private static List<LearnRule> rules(String id, JsonObject o) {
        List<LearnRule> out = new ArrayList<>();
        if (!o.has("learn")) {
            for (LearnRule.Type t : LearnRule.Type.values()) if (t != LearnRule.Type.ELDER) out.add(new LearnRule(t, null));
            return out;
        }
        for (JsonElement e : GsonHelper.getAsJsonArray(o, "learn")) {
            JsonObject r = GsonHelper.convertToJsonObject(e, "learn");
            String name = GsonHelper.getAsString(r, "type");
            LearnRule.Type type = LearnRule.Type.byName(name);
            if (type == null) {
                warn(id, "неизвестный способ изучения «" + name + "» — пропущен");
                continue;
            }
            ResourceLocation target = null;
            for (String key : List.of("recipe", "item", "block", "entity")) {
                if (!r.has(key)) continue;
                target = ResourceLocation.parse(GsonHelper.getAsString(r, key));
                boolean exists = switch (key) {
                    case "item" -> BuiltInRegistries.ITEM.containsKey(target);
                    case "block" -> BuiltInRegistries.BLOCK.containsKey(target);
                    case "entity" -> BuiltInRegistries.ENTITY_TYPE.containsKey(target);
                    default -> true; // рецепт проверим при сборке списка рецептов
                };
                if (!exists) warn(id, "в способе «" + name + "» нет такого id: " + target);
            }
            out.add(new LearnRule(type, target));
        }
        return out;
    }

    /** Список id и #тегов. Неизвестный id или пустой тег — WARN, не ошибка. */
    private static <T> Set<T> ids(String id, JsonObject o, String field, Registry<T> registry) {
        Set<T> out = new LinkedHashSet<>();
        if (!o.has(field)) return out;
        for (JsonElement e : GsonHelper.getAsJsonArray(o, field)) {
            String s = GsonHelper.convertToString(e, field);
            boolean tag = s.startsWith("#");
            ResourceLocation rl = ResourceLocation.tryParse(tag ? s.substring(1) : s);
            if (rl == null) {
                warn(id, field + ": неправильный id «" + s + "»");
            } else if (tag) {
                int before = out.size();
                for (Holder<T> h : registry.getTagOrEmpty(TagKey.create(registry.key(), rl))) out.add(h.value());
                if (out.size() == before && (rl.getNamespace().equals("c") || rl.getNamespace().equals("minecraft")
                        || net.neoforged.fml.ModList.get().isLoaded(rl.getNamespace()))) {
                    warn(id, field + ": тег " + s + " пустой или не существует");
                }
            } else if (!registry.containsKey(rl)) {
                // предмет мода, которого нет в сборке (dev, или мод убрали), — не ошибка: знание просто без него
                if (net.neoforged.fml.ModList.get().isLoaded(rl.getNamespace())) warn(id, field + ": неизвестный id " + rl);
                else SKIPPED.incrementAndGet();
            } else {
                out.add(registry.get(rl));
            }
        }
        return out;
    }

    /** Знание целиком из модов, которых нет в сборке: не загружаем и не ругаемся. */
    static final class AbsentMod extends RuntimeException {
        AbsentMod() {
            super(null, null, false, false);
        }
    }

    private static final java.util.concurrent.atomic.AtomicInteger SKIPPED = new java.util.concurrent.atomic.AtomicInteger();

    private static boolean onlyAbsentMods(JsonObject o) {
        boolean any = false;
        for (String field : List.of("items", "blocks", "entities")) {
            if (!o.has(field)) continue;
            for (JsonElement e : GsonHelper.getAsJsonArray(o, field)) {
                String s = e.getAsString();
                ResourceLocation rl = ResourceLocation.tryParse(s.startsWith("#") ? s.substring(1) : s);
                if (rl == null) return false;
                any = true;
                if (net.neoforged.fml.ModList.get().isLoaded(rl.getNamespace())) return false;
            }
        }
        return any;
    }

    static void warn(String id, String message) {
        VivaCore.LOGGER.warn("Viva Core, знания: {}/{}.json — {}", DIR, id, message);
    }

    Map<String, JsonElement> raw() {
        return new LinkedHashMap<>(raw);
    }
}
