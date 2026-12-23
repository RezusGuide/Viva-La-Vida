package dev.rezus.vivacore.orders;

import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

/**
 * Строка конфига {@code orders.pool}: {@code id|тип|стадия|цель|сколько|шпор}. Цель: bring — предмет или #тег; kill — моб или
 * «мод:*»; deliver — {@code site:crash}, {@code site:lab} или {@code point:<имя>} (точки ставит {@code /viva admin board point}).
 */
public record Order(String id, Type type, int stage, String target, int count, int spurs) {
    /** PLACE — поставить блок в деревне (подарок деревне, репутация 21.12). */
    public enum Type { BRING, KILL, DELIVER, PLACE }

    @Nullable
    public static Order parse(String line) {
        String[] p = line.split("\\|");
        if (p.length != 6 || !p[0].trim().matches("[a-z0-9_]+")) return null;
        try {
            Order o = new Order(p[0].trim(), Type.valueOf(p[1].trim().toUpperCase(Locale.ROOT)), Integer.parseInt(p[2].trim()), p[3].trim(),
                    Integer.parseInt(p[4].trim()), Integer.parseInt(p[5].trim()));
            return o.stage < 1 || o.stage > 5 || o.count < 1 || o.spurs < 0 ? null : o;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private boolean any() {
        return target.endsWith("*");
    }

    private boolean matches(ResourceLocation id) {
        return any() ? id.toString().startsWith(target.substring(0, target.length() - 1)) : id.toString().equals(target);
    }

    /** Выполним ли заказ: предмет, моб или место существуют. Строка с предметом удалённого мода просто не выпадает. */
    boolean possible(MinecraftServer server) {
        return switch (type) {
            case BRING -> BuiltInRegistries.ITEM.stream().anyMatch(i -> wants(new ItemStack(i)));
            // машины есть, только пока армия ОРИОНа живая: после отмены программы заказ не выполнить вовсе
            case KILL -> !(target.startsWith("vivacore:") && !dev.rezus.vivacore.army.Army.isActive(server)) && !(target.startsWith("spore:") && !sporeAround(server))
                    && BuiltInRegistries.ENTITY_TYPE.keySet().stream().anyMatch(this::matches);
            case DELIVER -> destination(server) != null;
            case PLACE -> BuiltInRegistries.BLOCK.containsKey(ResourceLocation.tryParse(target));
        };
    }

    /**
     * Заражённые Spore есть рядом (геймдизайнер, 23.12): идёт «Заражение рядом» или они уже у деревни. До фронта они только у Нексуса;
     * после победы над Нексусом — никогда, как машины после отмены ОРИОНа. Смотрится раз в день, при новом наборе.
     */
    static boolean sporeAround(MinecraftServer server) {
        if (dev.rezus.vivacore.structures.Structures.nexusDestroyed(server)) return false;
        return dev.rezus.vivacore.events.EventManager.isActive(server, dev.rezus.vivacore.events.EventKind.OUTBREAK) || sporeNear.test(server);
    }

    /** Мобы Spore в границе деревни (ставит деревня). */
    public static java.util.function.Predicate<MinecraftServer> sporeNear = s -> false;

    public boolean wants(ItemStack stack) {
        if (type != Type.BRING || stack.isEmpty() || stack.isDamaged()) return false;
        if (!target.startsWith("#")) return matches(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        ResourceLocation tag = ResourceLocation.tryParse(target.substring(1));
        return tag != null && stack.is(TagKey.create(Registries.ITEM, tag));
    }

    /** Подарок деревне: своё место в списке, раз за игру на игрока. */
    boolean gift() {
        return type == Type.PLACE;
    }

    /** Заказ «поставь»: этот ли блок. */
    boolean builds(net.minecraft.world.level.block.state.BlockState s) {
        return type == Type.PLACE && matches(BuiltInRegistries.BLOCK.getKey(s.getBlock()));
    }

    public boolean hunts(EntityType<?> mob) {
        return type == Type.KILL && matches(BuiltInRegistries.ENTITY_TYPE.getKey(mob));
    }

    /** Куда нести посылку (верхний мир); null — такого места пока нет. */
    @Nullable
    BlockPos destination(MinecraftServer server) {
        if (target.startsWith("site:")) {
            SiteType site = SiteType.byId(target.substring(5));
            return site == null ? null : Structures.position(server, site);
        }
        return target.startsWith("point:") ? OrdersData.get(server).points.get(target.substring(6)) : null;
    }
}
