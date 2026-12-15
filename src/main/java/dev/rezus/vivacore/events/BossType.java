package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Тип босса — одна строка конфига events.boss.types: «имя=сущность|множитель здоровья» и необязательно
 * «|таблица наград». Сущность — любая по id, из любого мода.
 */
public record BossType(String id, EntityType<?> entity, double health, ResourceKey<LootTable> loot) {
    private static final ResourceLocation DEFAULT_LOOT = ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "events/boss");

    /** Строка конфига → тип. null — строка с ошибкой или такой сущности нет (мод убран). */
    @Nullable
    public static BossType parse(String line) {
        int eq = line.indexOf('=');
        if (eq <= 0) return null;
        String[] p = line.substring(eq + 1).split("\\|");
        ResourceLocation entity = ResourceLocation.tryParse(p[0].trim());
        if (entity == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(entity)) return null;
        double health = 1;
        if (p.length > 1) {
            try {
                health = Double.parseDouble(p[1].trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        ResourceLocation loot = p.length > 2 ? ResourceLocation.tryParse(p[2].trim()) : DEFAULT_LOOT;
        if (loot == null || !(health > 0)) return null;
        return new BossType(line.substring(0, eq).trim(), BuiltInRegistries.ENTITY_TYPE.get(entity), health, ResourceKey.create(Registries.LOOT_TABLE, loot));
    }

    /** Все типы из конфига; строки с ошибками пропускаются (предупреждение — при запуске ивента). */
    public static Map<String, BossType> all() {
        Map<String, BossType> types = new LinkedHashMap<>();
        for (String line : VivaConfig.bossTypes()) {
            BossType t = parse(line);
            if (t != null) types.put(t.id(), t);
        }
        return types;
    }

    @Nullable
    public static BossType byId(String id) {
        return all().get(id);
    }
}
