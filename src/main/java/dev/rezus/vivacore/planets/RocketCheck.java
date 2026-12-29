package dev.rezus.vivacore.planets;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Предупреждения перед взлётом ракеты Northstar: пошёл отсчёт (10 секунд, его ещё можно отменить), а топлива хватает только туда
 * или на ком-то неполный скафандр. Старт не запрещаем. Мода может не быть, поэтому всё через отражение; сбой — запись в журнал.
 */
public final class RocketCheck {
    private RocketCheck() {}

    private static final TagKey<Item> SEALING = tag("oxygen_sealing"), SOURCES = tag("oxygen_sources");

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("northstar", name));
    }

    /** Из миксина: статус ракеты меняется. */
    public static void status(Entity rocket, Object status) {
        if (!Planets.enabled() || !(rocket.level() instanceof ServerLevel level) || !String.valueOf(status).equalsIgnoreCase("countdown")) return;
        try {
            // кот остаётся внизу: прощается, пока хозяин ещё рядом
            if (level.dimension() == Level.OVERWORLD) for (Entity e : rocket.getPassengers()) {
                if (e instanceof ServerPlayer p) dev.rezus.vivacore.companion.CatReactions.leave(p);
            }
            for (Component line : warnings(level, rocket)) {
                for (Entity e : rocket.getPassengers()) if (e instanceof ServerPlayer p) p.sendSystemMessage(line);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            VivaCore.LOGGER.warn("Viva Core: ракету перед взлётом проверить не вышло", e);
        }
    }

    static List<Component> warnings(ServerLevel level, Entity rocket) throws ReflectiveOperationException {
        List<Component> out = new ArrayList<>();
        Object contraption = call(rocket, "getContraption");
        Object destination = contraption.getClass().getField("destination").get(contraption);
        boolean endless = contraption.getClass().getField("infiniteFuel").getBoolean(contraption);
        if (destination != null) {
            @SuppressWarnings("unchecked") ServerLevel to = level.getServer().getLevel((ResourceKey<Level>) call(destination, "dimKey"));
            if (to != null && to != level && !endless) {
                // обратный билет нужен только с планеты: на Земле топливо есть
                float have = ((Number) call(contraption, "calculateAvailableFuel")).floatValue();
                float need = cost(contraption, level, to) + cost(contraption, to, level);
                if (to.dimension() != Level.OVERWORLD && have < need * VivaConfig.planetsFuelReserve()) out.add(Component.translatable("vivacore.planets.rocket.fuel"));
            }
            if (to != null && to.dimension() != Level.OVERWORLD) for (Entity e : rocket.getPassengers()) {
                if (e instanceof ServerPlayer p && !p.isCreative() && !suited(p)) out.add(Component.translatable("vivacore.planets.rocket.suit", p.getDisplayName()));
            }
        }
        return out;
    }

    private static float cost(Object contraption, Level from, Level to) throws ReflectiveOperationException {
        Method m = method(contraption, "calculateRequiredFuel", 4);
        Object cost = m.invoke(contraption, call(from, "northstar$planet"), call(from, "northstar$dimension"), call(to, "northstar$planet"), call(to, "northstar$dimension"));
        return ((Number) call(cost, "total")).floatValue();
    }

    /** Четыре части скафандра и кислорода не меньше, чем на planets.suitOxygen секунд. */
    private static boolean suited(ServerPlayer p) {
        int oxygen = 0;
        for (ItemStack armor : p.getArmorSlots()) {
            if (!armor.is(SEALING)) return false;
            if (armor.is(SOURCES)) oxygen = oxygen(armor);
        }
        return oxygen >= VivaConfig.planetsSuitOxygen();
    }

    private static int oxygen(ItemStack stack) {
        var type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("northstar", "oxygen"));
        return type != null && stack.get(type) instanceof Integer i ? i : 0;
    }

    private static Object call(Object on, String name) throws ReflectiveOperationException {
        return method(on, name, 0).invoke(on);
    }

    private static Method method(Object on, String name, int args) throws NoSuchMethodException {
        for (Method m : on.getClass().getMethods()) if (m.getName().equals(name) && m.getParameterCount() == args) return m;
        throw new NoSuchMethodException(on.getClass().getName() + "." + name);
    }
}
