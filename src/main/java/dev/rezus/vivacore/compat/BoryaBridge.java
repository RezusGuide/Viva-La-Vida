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
 * Мод «Кот-компаньон» (borya_local 0.21.16; в сборке — наш форк на NeoForge из папки «Borya Fork», задача 15; старый
 * jar для Fabric через Sinytra Connector тоже работает, кроме реплик кота) — только рефлексия, мод не обязателен.
 * Реплики своего кота — через {@code local.borya.BoryaApi} форка ({@link #say}, {@link #hasCat}). Хрупкие места при обновлении: класс {@code local.borya.Friend}, его поле {@code memory} и метод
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

    /** Хозяин личного кота; null — не кот, ничей или мод изменился. */
    @Nullable
    public static UUID owner(Entity e) {
        if (broken || !isCat(e)) return null;
        try {
            if (memory == null) resolve(e.getClass());
            Object m = memory.get(e);
            return m != null && owner.get(m) instanceof UUID id ? id : null;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return null; // об этом скажет cat()
        }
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
     * Нужно только старому jar через Sinytra Connector: форк на NeoForge строит атрибуты после регистрации, тогда
     * добавлять нечего и метод молчит.
     * <p>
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

    // ---------------------------------------------------------------- BoryaApi форка

    private static boolean apiTried;
    @Nullable private static Method apiHasCat;
    @Nullable private static Method apiSay;
    /** Есть с vlv.4; без него кот просто не ведёт. */
    @Nullable private static Method apiLead;
    /** Есть с vlv.7; без него кот после сброса не представится заново, остальное работает. */
    @Nullable private static Method apiResetIntro;

    /** BoryaApi форка (версия 1+) или null: мода нет или это старый jar для Fabric. */
    private static boolean api() {
        if (!apiTried) {
            apiTried = true;
            if (!ModList.get().isLoaded(MOD_ID)) return false;
            try {
                Class<?> c = Class.forName("local.borya.BoryaApi", true, BoryaBridge.class.getClassLoader());
                apiHasCat = c.getMethod("hasCat", net.minecraft.server.level.ServerPlayer.class);
                apiSay = c.getMethod("say", net.minecraft.server.level.ServerPlayer.class, net.minecraft.network.chat.Component.class);
                try {
                    apiLead = c.getMethod("lead", net.minecraft.server.level.ServerPlayer.class, net.minecraft.core.BlockPos.class, double.class, int.class);
                } catch (NoSuchMethodException old) {
                    VivaCore.LOGGER.info("Viva Core: кот старше vlv.4 — к деревне не поведёт, останется метка в Летописи");
                }
                try {
                    apiResetIntro = c.getMethod("resetIntro", net.minecraft.server.level.ServerPlayer.class);
                } catch (NoSuchMethodException old) {
                    VivaCore.LOGGER.info("Viva Core: кот старше vlv.7 — знакомство с ним не сбросить (/viva admin intro reset)");
                }
            } catch (ReflectiveOperationException | LinkageError ex) {
                VivaCore.LOGGER.info("Viva Core: у кота нет BoryaApi (не форк сборки) — реакции кота выключены: {}", ex.toString());
                apiHasCat = null;
                apiSay = null;
            }
        }
        return apiSay != null;
    }

    /** Свой кот игрока рядом с ним и может говорить. */
    public static boolean hasCat(net.minecraft.server.level.ServerPlayer player) {
        if (!api()) return false;
        try {
            return (boolean) apiHasCat.invoke(null, player);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            apiSay = null;
            VivaCore.LOGGER.warn("Viva Core: BoryaApi.hasCat упал, реакции кота выключены: {}", ex.toString());
            return false;
        }
    }

    /** Свой кот говорит хозяину строку (в формате мода). false — кота рядом нет. */
    public static boolean say(net.minecraft.server.level.ServerPlayer player, net.minecraft.network.chat.Component line) {
        if (!api()) return false;
        try {
            return (boolean) apiSay.invoke(null, player, line);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            apiSay = null;
            VivaCore.LOGGER.warn("Viva Core: BoryaApi.say упал, реакции кота выключены: {}", ex.toString());
            return false;
        }
    }

    /** Свой кот ведёт хозяина к точке: впереди него, пока тот не ближе radius или не прошло seconds. false — вести некому. */
    public static boolean lead(net.minecraft.server.level.ServerPlayer player, net.minecraft.core.BlockPos to, double radius, int seconds) {
        if (!api() || apiLead == null) return false;
        try {
            return (boolean) apiLead.invoke(null, player, to, radius, seconds);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            apiLead = null;
            VivaCore.LOGGER.warn("Viva Core: BoryaApi.lead упал, кот к деревне не ведёт: {}", ex.toString());
            return false;
        }
    }

    /** Кот забывает знакомство: при появлении представится, как в первый раз. false — кота нет или мод старый. */
    public static boolean resetIntro(net.minecraft.server.level.ServerPlayer player) {
        if (!api() || apiResetIntro == null) return false;
        try {
            return (boolean) apiResetIntro.invoke(null, player);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            apiResetIntro = null;
            VivaCore.LOGGER.warn("Viva Core: BoryaApi.resetIntro упал: {}", ex.toString());
            return false;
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
