package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaCore;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.neoforged.fml.ModList;

/**
 * Мод «Кот-компаньон» (borya_local 0.21.16, Fabric, у нас идёт через Sinytra Connector) — только рефлексия, мод не
 * обязателен. Хрупкие места при обновлении: класс {@code local.borya.Friend}, его поле {@code memory} и метод
 * {@code down()}, поля {@code owner} и {@code name} в {@code local.borya.Memory}. Не нашлось — одна строка в логе, и
 * функция молчит.
 */
public final class BoryaBridge {
    private BoryaBridge() {}

    public static final String MOD_ID = "borya_local";
    private static final String CAT_CLASS = "local.borya.Friend";

    private static boolean broken;
    private static Field memory;
    private static Field owner;
    private static Field name;
    private static Method down;

    /** Личный кот: сущность, хозяин, имя. */
    public record Cat(Mob entity, UUID owner, String name) {}

    public static boolean isCat(Entity e) {
        return e.getClass().getName().equals(CAT_CLASS);
    }

    /** Кот, который в состоянии говорить, или null: не кот, без хозяина, без сознания, мод изменился. */
    @Nullable
    public static Cat cat(Entity e) {
        if (broken || !(e instanceof Mob mob) || !isCat(e)) return null;
        try {
            if (memory == null) resolve(e.getClass());
            Object m = memory.get(e);
            if (m == null || (boolean) down.invoke(e)) return null;
            return owner.get(m) instanceof UUID id && name.get(m) instanceof String n ? new Cat(mob, id, n) : null;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            broken = true;
            VivaCore.LOGGER.warn("Viva Core: мод «Кот-компаньон» изменился, реплики о чужих котах выключены: {}", ex.toString());
            return null;
        }
    }

    /**
     * Sinytra Connector запускает моды Fabric раньше, чем зарегистрированы атрибуты NeoForge, и кот остаётся без
     * neoforge:nametag_distance и swim_speed: клиент падал при отрисовке его имени (найдено в двух клиентах по сети).
     * После загрузки всех модов пересобираем набор атрибутов кота, добавив недостающие. Свои значения кота не меняются.
     */
    public static void completeAttributes() {
        if (!ModList.get().isLoaded(MOD_ID)) return;
        try {
            Field stats = Class.forName("local.borya.Borya", true, BoryaBridge.class.getClassLoader()).getField("stats");
            AttributeSupplier before = (AttributeSupplier) stats.get(null);
            AttributeSupplier mob = Mob.createMobAttributes().build();
            AttributeSupplier.Builder builder = new AttributeSupplier.Builder(before);
            List<String> added = new ArrayList<>();
            BuiltInRegistries.ATTRIBUTE.holders().forEach(a -> {
                if (!mob.hasAttribute(a) || before.hasAttribute(a)) return;
                builder.add(a, mob.getBaseValue(a));
                added.add(a.getRegisteredName());
            });
            if (added.isEmpty()) return;
            stats.set(null, builder.build());
            VivaCore.LOGGER.info("Viva Core: личному коту добавлены атрибуты NeoForge: {}", added);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            VivaCore.LOGGER.warn("Viva Core: атрибуты личного кота не дополнены, возможен вылет клиента: {}", ex.toString());
        }
    }

    private static void resolve(Class<?> friend) throws ReflectiveOperationException {
        Field m = friend.getDeclaredField("memory");
        m.setAccessible(true);
        owner = m.getType().getDeclaredField("owner");
        owner.setAccessible(true);
        name = m.getType().getDeclaredField("name");
        name.setAccessible(true);
        down = friend.getDeclaredMethod("down");
        down.setAccessible(true);
        memory = m;
    }
}
