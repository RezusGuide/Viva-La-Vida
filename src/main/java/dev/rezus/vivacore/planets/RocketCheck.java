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
 * или на ком-то неполный скафандр. Запрещаем старт к планете, до которой ещё не дошла очередь, а пока планеты выключены — любой старт с Земли ({@link #closed}). Мода может не быть, поэтому всё через отражение; сбой — запись в журнал.
 */
public final class RocketCheck {
    private RocketCheck() {}

    private static final TagKey<Item> SEALING = tag("oxygen_sealing"), SOURCES = tag("oxygen_sources"), HEAT = tag("heat_resistant");

    /** Жарче этого Northstar поджигает всех, у кого не каждая часть скафандра держит жару ({@code NorthstarTemperature.tickEntity}). */
    private static final float BURNS = 300;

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

    /** Из миксина, перед самым отсчётом: дорога к планете закрыта, пока не очищена предыдущая. true — не стартовать, причина уже в чате. */
    public static boolean closed(Entity rocket, net.minecraft.world.entity.player.Player pilot) {
        if (!(rocket.level() instanceof ServerLevel level)) return false;
        if (grounded(level.dimension())) {
            pilot.sendSystemMessage(Component.translatable("vivacore.planets.rocket.later").withStyle(net.minecraft.ChatFormatting.RED));
            return true;
        }
        try {
            Object contraption = call(rocket, "getContraption"), destination = contraption.getClass().getField("destination").get(contraption);
            if (destination == null) return false;
            @SuppressWarnings("unchecked") ResourceKey<Level> to = (ResourceKey<Level>) call(destination, "dimKey");
            if (!Planets.reachable(to) || early(level.getServer(), to)) {
                pilot.sendSystemMessage(Component.translatable("vivacore.planets.rocket.later").withStyle(net.minecraft.ChatFormatting.RED));
                return true;
            }
            if (!Planets.enabled()) return false;
            Planet first = Planets.barrier(level.getServer(), to);
            if (first == null) return false;
            pilot.sendSystemMessage(Component.translatable("vivacore.planets.rocket.closed", first.title(), Planets.percent(Planets.infection(level.getServer(), first)))
                    .withStyle(net.minecraft.ChatFormatting.RED));
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            VivaCore.LOGGER.warn("Viva Core: порядок планет перед взлётом проверить не вышло", e);
            return false;
        }
    }

    /** Измерение ещё закрыто стадией: игрока туда не пустят, и ракета улетела бы без него, а он остался бы в небе (геймдизайнер, 1.01). */
    static boolean early(net.minecraft.server.MinecraftServer server, ResourceKey<Level> to) {
        return to != Level.OVERWORLD && dev.rezus.vivacore.knowledge.KnowledgeEvents.dimensionStage(to.location()) > dev.rezus.vivacore.stage.ServerStage.get(server);
    }

    /** К другой планете без навигатора Northstar не пускает, но причину не называет (геймдизайнер, 1.01). true — сказали сами. */
    public static boolean lost(Entity rocket, net.minecraft.world.entity.player.Player pilot) {
        if (!(rocket.level() instanceof ServerLevel level)) return false;
        try {
            Object contraption = call(rocket, "getContraption"), destination = contraption.getClass().getField("destination").get(contraption);
            if (destination == null || contraption.getClass().getField("hasInterplanetaryNavigator").getBoolean(contraption)) return false;
            @SuppressWarnings("unchecked") ServerLevel to = level.getServer().getLevel((ResourceKey<Level>) call(destination, "dimKey"));
            if (to == null) return false;
            Object from = call(level, "northstar$planet"), there = call(to, "northstar$planet");
            Class<?> planet = Class.forName("com.lightning.northstar.planet.Planet", true, rocket.getClass().getClassLoader());
            if (!(boolean) Class.forName("com.lightning.northstar.planet.data.PlanetProperties", true, rocket.getClass().getClassLoader())
                    .getMethod("isInterplanetary", planet, planet).invoke(null, from, there)) return false;
            pilot.sendSystemMessage(Component.translatable("vivacore.planets.rocket.navigator").withStyle(net.minecraft.ChatFormatting.RED));
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            VivaCore.LOGGER.warn("Viva Core: навигатор перед взлётом проверить не вышло", e);
            return false;
        }
    }

    /** Планеты выключены (planets.enabled), и оператор не снял запрет: с Земли не летаем, домой — можно (Мыслитель, 31.12). */
    static boolean grounded(ResourceKey<Level> from) {
        return from == Level.OVERWORLD && !Planets.enabled() && !VivaConfig.planetsLaunch();
    }

    /** С какой скорости (блоков в секунду) и на какой высоте напоминать о торможении: с полной скорости 100 тормозной путь около 510 блоков, остальное — время взяться за пробел (с 700 геймдизайнер дважды не успел, 31.12). */
    private static final float FAST = 15, HIGH = 1100;

    /**
     * Спуск: после прилёта пульт сбрасывается, и без тормоза ракета разбивается (геймдизайнер разбился так дважды, 30.12). Своя
     * строка Northstar об этом мелкая и занимает место над хотбаром каждый тик, поэтому подсказка — крупно посередине.
     */
    public static void descending(Entity rocket, float velocity, boolean braking, float landing) {
        if (!(rocket.level() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        try {
            if (!String.valueOf(call(rocket, "getStatus")).equalsIgnoreCase("descending")) return;
            Object contraption = call(rocket, "getContraption");
            boolean auto = contraption.getClass().getField("hasAutoLander").getBoolean(contraption);
            var pilot = (java.util.Optional<?>) call(rocket, "getControllingPlayer");
            String key = advice(pilot.isPresent(), RocketPilot.waiting(rocket), auto, braking, -velocity * 20, rocket.getY() - landing);
            if (key == null) return;
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, rocket.getBoundingBox().inflate(2))) {
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(0, 25, 5));
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.translatable(key).withStyle(net.minecraft.ChatFormatting.RED)));
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.empty()));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            VivaCore.LOGGER.warn("Viva Core: подсказка на спуске не вышла", e);
        }
    }

    /**
     * Пока за пультом никого нет, ракета опускается с безопасной скоростью (решение Мыслителя 30.12): после прилёта пульт
     * сбрасывается, и она разгонялась до 100 блоков в секунду. Топливо не тратится. Взялись за пульт — всё как в Northstar.
     */
    public static float unpiloted(Entity rocket, float velocity) {
        if (velocity >= 0 || rocket.level().isClientSide) return velocity;
        try {
            if (!String.valueOf(call(rocket, "getStatus")).equalsIgnoreCase("descending")) return velocity;
            RocketPilot.release(rocket);
            if (((java.util.Optional<?>) call(rocket, "getControllingPlayer")).isPresent()) return velocity;
            Object contraption = call(rocket, "getContraption");
            if (contraption.getClass().getField("hasAutoLander").getBoolean(contraption)) return velocity;
            return Math.max(velocity, -safeSpeed(rocket) * 0.8f / 20); // с запасом: за тик ракета ещё немного разгонится
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (!warned) VivaCore.LOGGER.warn("Viva Core: ракету без пилота не придержать", e);
            warned = true;
            return velocity;
        }
    }

    private static boolean warned;

    /** Сколько тиков тормоз держится после последнего нажатия: при слабом FPS или связи удержание рвётся, и ракета тормозила рывками до взрыва. */
    private static final int BRAKE_HOLD = 20;

    /** До какого тика тормозить; пробел у Create — клавиша 4. */
    public static long brake(java.util.Collection<Integer> held, long now, long until) {
        return brakes(held) ? now + BRAKE_HOLD : until;
    }

    static boolean brakes(java.util.Collection<Integer> held) {
        return held.contains(4);
    }

    /** Пилот не тормозит, а дальше уже не успеть: ракета тормозит сама, своими двигателями (Мыслитель, 31.12). */
    public static boolean mustBrake(Entity rocket, float velocity, float landing) {
        if (velocity >= 0 || rocket.level().isClientSide) return false;
        try {
            return late(-velocity, rocket.getY() - landing, safeSpeed(rocket) / 20)
                    && String.valueOf(call(rocket, "getStatus")).equalsIgnoreCase("descending");
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (!warned) VivaCore.LOGGER.warn("Viva Core: ракету у земли не притормозить", e);
            warned = true;
            return false;
        }
    }

    /**
     * Скорости — блоков за тик. Northstar тормозит не сильнее 0,025 за тик, то есть путь — v² / 0,05: со 100 блоков в секунду 500.
     * Полуторный запас — на слабые двигатели. Высота NaN или бесконечность — земли не видно, решать рано.
     */
    static boolean late(float speed, double height, float safe) {
        return speed > safe * 0.8f && height <= speed * speed / 0.05 * 1.5 + 10;
    }

    /** Настройка Northstar landingMaxSafeSpeed, блоков в секунду: быстрее — взрыв при посадке. */
    private static float safeSpeed(Entity rocket) throws ReflectiveOperationException {
        Object server = Class.forName("com.lightning.northstar.config.NorthstarConfigs", true, rocket.getClass().getClassLoader()).getMethod("server").invoke(null);
        return ((Number) call(server.getClass().getField("landingMaxSafeSpeed").get(server), "get")).floatValue();
    }

    /** Что сказать на спуске: за пульт, тормозить или ничего; seated — вернули за пульт, ждём пробела. Высота NaN — земли ещё не видно. */
    @javax.annotation.Nullable
    static String advice(boolean pilot, boolean seated, boolean auto, boolean braking, float speed, double height) {
        if (auto) return null;
        if (!pilot) return seated ? "vivacore.planets.rocket.brake" : "vivacore.planets.rocket.pilot";
        return !braking && speed > FAST && !(height >= HIGH) ? "vivacore.planets.rocket.brake" : null;
    }

    /** Ракета не стоит на месте в ожидании: отсчёт, подъём или спуск. */
    public static boolean flying(Entity rocket) {
        try {
            return !String.valueOf(call(rocket, "getStatus")).equalsIgnoreCase("waiting");
        } catch (ReflectiveOperationException e) {
            return false;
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
            if (to != null && to != level && scorching(hottest(to))) for (Entity e : rocket.getPassengers()) {
                if (e instanceof ServerPlayer p && !p.isCreative() && !holdsHeat(p.getArmorSlots())) out.add(Component.translatable("vivacore.planets.rocket.heat", p.getDisplayName()));
            }
        }
        return out;
    }

    /** Самая высокая температура измерения по данным Northstar (на Меркурии — днём под небом); нет данных — NaN. */
    private static float hottest(Level to) throws ReflectiveOperationException {
        Object dimension = call(to, "northstar$dimension");
        return dimension != null && call(dimension, "averageTemperature") instanceof org.joml.Vector2f t ? Math.max(t.x, t.y) : Float.NaN;
    }

    static boolean scorching(float temperature) {
        return temperature > BURNS;
    }

    /** Держат ли жару все четыре части: Northstar хватает одной неподходящей, чтобы поджечь. */
    static boolean holdsHeat(Iterable<ItemStack> armor) {
        for (ItemStack a : armor) if (!a.is(HEAT)) return false;
        return true;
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

    private static final java.util.Map<String, Method> METHODS = new java.util.concurrent.ConcurrentHashMap<>();

    private static Object call(Object on, String name) throws ReflectiveOperationException {
        return method(on, name, 0).invoke(on);
    }

    private static Method method(Object on, String name, int args) throws NoSuchMethodException {
        Method known = METHODS.get(on.getClass().getName() + "." + name + args); // спуск спрашивает каждый тик
        if (known != null) return known;
        for (Method m : on.getClass().getMethods()) if (m.getName().equals(name) && m.getParameterCount() == args) {
            METHODS.put(on.getClass().getName() + "." + name + args, m);
            return m;
        }
        throw new NoSuchMethodException(on.getClass().getName() + "." + name);
    }
}
