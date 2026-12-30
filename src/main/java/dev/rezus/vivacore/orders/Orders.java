package dev.rezus.vivacore.orders;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.knowledge.KnowledgePages;
import dev.rezus.vivacore.shop.Coins;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Заказы деревни: N строк на игровой день из {@code orders.pool} по стадии сервера, одни на всех, но счёт — у каждого игрока.
 * Набор меняется не по таймеру: день сверяется, когда открывают доску, убивают моба из заказа или несут посылку.
 * Дальняя посылка (лаборатория, Нексус) — исключение: её взяли — ждут {@code orders.longDays} дней поверх новых наборов ({@code OrdersData.Far}).
 * Номеров в «09 Тесты» нет — {@code OrdersGameTests}.
 */
public final class Orders {
    private Orders() {}

    /** Где игрок открыл заказы: сдать издалека нельзя. */
    private record Desk(Vec3 at, boolean elder) {}

    private static final double REACH = 8;
    private static final Map<UUID, Desk> DESKS = new HashMap<>();
    /** Только для тестов: день вместо часов мира (время в тестах менять нельзя). */
    @Nullable
    static Long testDay;

    /** Срочные заказы стройки деревни (Р1, агент деревни): у каждого игрока свои, сверх обычных. */
    public static java.util.function.Function<ServerPlayer, List<Order>> urgent = p -> List.of();
    /** Сдан заказ (любой): стройка считает свои срочные. */
    public static java.util.function.BiConsumer<ServerPlayer, Order> finished = (p, o) -> {};
    /** Автор заказа живёт в деревне (ставит деревня): просьбу соседа, который ещё не пришёл, на доску не берём. */
    public static java.util.function.BiPredicate<MinecraftServer, String> authorHere = (s, id) -> true;

    private static List<? extends String> source;
    private static Map<String, Order> pool = Map.of();

    public static void register(IEventBus bus) {
        bus.addListener(Orders::onDeath);
        FactoryOrders.register(bus);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> DESKS.remove(e.getEntity().getUUID()));
    }

    public static Map<String, Order> pool() {
        List<? extends String> s = VivaConfig.ordersPool();
        if (s != source) { // конфиг перечитан — список новый
            Map<String, Order> m = new LinkedHashMap<>();
            for (String line : s) {
                Order o = Order.parse(line);
                if (o == null) VivaCore.LOGGER.warn("Viva Core: заказы — строка не разобрана: {}", line);
                else m.put(o.id(), o);
            }
            pool = m;
            source = s;
        }
        return pool;
    }

    static long day(MinecraftServer server) {
        return testDay != null ? testDay : server.overworld().getDayTime() / 24000L;
    }

    /** Заказы на сегодня; наступил новый день — новый набор. */
    public static List<Order> today(MinecraftServer server) {
        OrdersData d = OrdersData.get(server);
        if (d.day != day(server)) reroll(server);
        List<Order> out = new ArrayList<>();
        // дальние посылки прошлых дней — первыми: «холодно» прячет последний заказ, и это не должна быть взятая посылка
        d.far.forEach((id, f) -> {
            if (!d.today.contains(id) && pool().containsKey(id) && f.shown(null, VivaConfig.ordersShared(), d.day)) out.add(pool().get(id));
        });
        for (String id : d.today) if (pool().containsKey(id) && !pool().get(id).gift()) out.add(pool().get(id));
        return out;
    }

    /** Заказы дня, которые видит игрок: по репутации в деревне на один меньше или ни одного; последним — его подарок деревне. */
    public static List<Order> today(ServerPlayer p) {
        List<Order> all = new ArrayList<>(today(p.server));
        OrdersData d = OrdersData.get(p.server);
        // доска не общая: свою дальнюю посылку игрок отнёс раньше — ему она больше не нужна
        all.removeIf(o -> d.far.containsKey(o.id()) && !d.far.get(o.id()).shown(p.getUUID(), VivaConfig.ordersShared(), d.day));
        int n = dev.rezus.vivacore.village.Reputation.orders(p, all.size());
        List<Order> out = n >= all.size() ? all : new ArrayList<>(all.subList(0, n));
        // «Холодно» отнимает один обычный заказ, но не подарок: это способ помириться. Кому заказов нет вовсе — нет и подарка
        if (dev.rezus.vivacore.village.Reputation.orders(p, 2) > 0) out.addAll(urgent.apply(p)); // беда — просьба о помощи, но изгою и её не скажут
        Order gift = dev.rezus.vivacore.village.Reputation.orders(p, 2) > 0 ? gift(p) : null;
        if (gift != null) out.add(gift);
        return out;
    }

    /**
     * Подарок деревне на сегодня — сверх {@code perDay}, не больше одного в день, каждый раз за игру (геймдизайнер, 21.12: иначе
     * деревню завалит). У каждого игрока свой; начатый предлагается, пока не сдан. null — всё подарено.
     */
    @Nullable
    static Order gift(ServerPlayer p) {
        today(p.server); // новый день — сначала новый набор: вчерашнее «сдано» относится к прежнему
        OrderProgress pr = progress(p);
        int stage = ServerStage.get(p.server);
        List<Order> left = new ArrayList<>();
        for (Order o : pool().values()) {
            if (!o.gift()) continue;
            if (pr.done().contains(o.id())) return o; // сегодняшний уже сдан — виден до завтра, второго нет
            if (o.stage() <= stage && !pr.given().contains(o.id()) && o.possible(p.server)) left.add(o);
        }
        if (left.isEmpty()) return null;
        for (Order o : left) if (pr.placed().containsKey(o.id())) return o;
        return left.get(new Random(p.getUUID().getLeastSignificantBits() ^ pr.roll() * 31L).nextInt(left.size()));
    }

    /**
     * Игрок поставил блок в деревне: идёт заказ «поставь» на этот блок — засчитан. true — блок стал подарком деревне.
     */
    public static boolean placed(ServerPlayer p, net.minecraft.world.level.block.state.BlockState s) {
        if (!VivaConfig.ordersEnabled()) return false;
        for (Order o : today(p)) {
            if (!o.builds(s)) continue;
            OrderProgress pr = progress(p);
            int n = pr.placed().getOrDefault(o.id(), 0);
            if (n >= o.count() || pr.done().contains(o.id())) continue;
            p.setData(OrdersRegistry.PROGRESS, pr.withPlaced(o.id()));
            p.displayClientMessage(Component.translatable(n + 1 == o.count() ? "vivacore.orders.kill.ready" : "vivacore.orders.kill",
                    Component.translatable("vivacore.orders." + o.id()), n + 1, o.count()), true);
            return true;
        }
        return false;
    }

    /** Новый набор: половина (с округлением вверх) — своей стадии, остальное — любые открытые. Вчерашние — только когда новых не осталось. */
    static void reroll(MinecraftServer server) {
        OrdersData d = OrdersData.get(server);
        long now = day(server);
        d.far.values().forEach(f -> f.until = Math.min(f.until, now + VivaConfig.ordersLongDays())); // время мира отмотали назад — не ждать сто дней
        d.far.values().removeIf(f -> f.until <= now);
        int stage = ServerStage.get(server), want = perDay(server);
        List<Order> own = new ArrayList<>(), rest = new ArrayList<>();
        for (Order o : pool().values()) {
            if (!o.gift() && !d.far.containsKey(o.id()) && o.stage() <= stage && o.possible(server) && authorHere.test(server, o.id())) (o.stage() == stage ? own : rest).add(o);
        }
        RandomSource random = server.overworld().random;
        shuffle(own, d.today, random);
        int fresh = (int) own.stream().filter(o -> !d.today.contains(o.id())).count();
        // своей стадии — половина доски, но не больше половины её пула: иначе сегодня все свои, завтра ни одного (геймдизайнер, 23.12)
        boolean shared = VivaConfig.ordersShared();
        // прежних стадий нет (стадия 1) — брать не из чего, своих не ограничиваем
        int ownMax = shared && !rest.isEmpty() ? (own.size() + 1) / 2 : own.size();
        List<Order> picked = new ArrayList<>(own.subList(0, Math.min(Math.min(fresh, ownMax), (want + 1) / 2)));
        if (!shared) rest.addAll(own.subList(picked.size(), own.size()));
        shuffle(rest, d.today, random);
        for (Order o : rest) if (picked.size() < want) picked.add(o);
        // общая доска: прежних стадий не хватило — своей стадии ещё, но до половины её пула; лишние — завтра. Не хватает — доска короче
        if (shared) for (Order o : own.subList(picked.stream().filter(own::contains).toList().size(), ownMax)) if (picked.size() < want) picked.add(o);
        d.day = now;
        d.roll++;
        d.today = picked.stream().map(Order::id).toList();
        d.doneBy.clear();
        d.doneName.clear();
        d.setDirty();
    }

    /**
     * Сколько заказов на доске в день. Общая доска — по жителю на заказ (orders.perResident), от minPerDay до maxPerDay; разных заказов
     * меньше — сколько есть, без повторов. Не общая — perDay и прибавка уровня деревни, как раньше.
     */
    public static int perDay(MinecraftServer server) {
        if (!VivaConfig.ordersShared()) return VivaConfig.ordersPerDay() + dev.rezus.vivacore.village.Growth.orders(server);
        int n = dev.rezus.vivacore.village.Growth.residents(server) * VivaConfig.ordersPerResident();
        return Math.clamp(n, VivaConfig.ordersMin(), Math.max(VivaConfig.ordersMin(), VivaConfig.ordersMax()));
    }

    /**
     * Общая доска: кто уже сдал этот заказ сегодня — имя, если не этот игрок; null — никто, доска не общая или заказ не с доски
     * (подарок деревне и срочные — личные).
     */
    @Nullable
    public static String takenBy(ServerPlayer p, String id) {
        if (!VivaConfig.ordersShared()) return null;
        OrdersData d = OrdersData.get(p.server);
        OrdersData.Far far = d.far.get(id);
        if (far != null) {
            OrdersData.Done x = far.closed(p.getUUID(), true);
            return x == null || far.done.containsKey(p.getUUID()) ? null : x.name();
        }
        if (d.day != day(p.server) || !d.today.contains(id)) return null;
        java.util.UUID by = d.doneBy.get(id);
        return by == null || by.equals(p.getUUID()) ? null : d.doneName.getOrDefault(id, "?");
    }

    /** Посылка дальняя: за день туда не дойти, её ждут {@code orders.longDays} дней. */
    static boolean isLong(MinecraftServer server, Order o) {
        if (o.type() != Order.Type.DELIVER || VivaConfig.ordersLongDays() <= 1) return false;
        BlockPos to = o.destination(server), from = server.overworld().getSharedSpawnPos();
        return to != null && Math.hypot(to.getX() - from.getX(), to.getZ() - from.getZ()) >= VivaConfig.ordersLongFrom();
    }

    /** Сколько дней ещё ждут дальнюю посылку, считая сегодня (не взята — сколько будут ждать); 0 — обычный заказ. */
    static int daysLeft(MinecraftServer server, Order o) {
        OrdersData.Far far = OrdersData.get(server).far.get(o.id());
        return far != null ? (int) Math.max(1, far.until - day(server)) : isLong(server, o) ? VivaConfig.ordersLongDays() : 0;
    }

    /** Вчерашние — в конец: два дня подряд одно и то же, только когда больше нечего. */
    private static void shuffle(List<Order> list, List<String> yesterday, RandomSource random) {
        Collections.shuffle(list, new Random(random.nextLong()));
        list.sort(Comparator.comparing(o -> yesterday.contains(o.id())));
    }

    static OrderProgress progress(ServerPlayer p) {
        return p.getData(OrdersRegistry.PROGRESS).in(OrdersData.get(p.server).roll, day(p.server));
    }

    /** Сколько заказов игрок сдал за всё время (староста, задача 24). */
    public static int total(ServerPlayer p) {
        return p.getData(OrdersRegistry.PROGRESS).total();
    }

    // ---------------------------------------------------------------- экран

    public static void open(ServerPlayer p, Vec3 at, boolean elder) {
        if (!VivaConfig.ordersEnabled()) {
            p.displayClientMessage(Component.translatable("vivacore.orders.closed"), true);
            return;
        }
        DESKS.put(p.getUUID(), new Desk(at, elder));
        PacketDistributor.sendToPlayer(p, state(p, elder));
    }

    static OrdersNetwork.State state(ServerPlayer p, boolean elder) {
        List<OrdersNetwork.Row> rows = new ArrayList<>();
        List<Order> today = today(p);
        OrderProgress pr = progress(p);
        for (Order o : today) {
            BlockPos to = o.type() == Order.Type.DELIVER ? o.destination(p.server) : null;
            String by = takenBy(p, o.id());
            OrdersData.Far far = OrdersData.get(p.server).far.get(o.id());
            boolean done = pr.done().contains(o.id()) || by != null || far != null && far.done.containsKey(p.getUUID());
            rows.add(new OrdersNetwork.Row(o.id(), o.type().ordinal(), o.target(), o.count(), o.spurs(), have(p, o, pr), done,
                    to == null ? BlockPos.ZERO : to, by == null ? "" : by, done ? 0 : daysLeft(p.server, o)));
        }
        return new OrdersNetwork.State(elder, rows, pr.coins(), cap(p.server), pr.total(), FactoryOrders.view(p));
    }

    private static int have(ServerPlayer p, Order o, OrderProgress pr) {
        if (o.gift()) return pr.done().contains(o.id()) ? o.count() : pr.placed().getOrDefault(o.id(), 0);
        OrdersData.Far far = OrdersData.get(p.server).far.get(o.id());
        if (far != null) return far.taken.contains(p.getUUID()) ? 1 : 0; // взял вчера — сегодня «взять ещё раз»
        if (o.type() != Order.Type.BRING) return pr.count().getOrDefault(o.id(), 0);
        int n = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (o.wants(inv.getItem(i))) n += inv.getItem(i).getCount();
        return n;
    }

    static int cap(MinecraftServer server) {
        List<? extends Integer> caps = VivaConfig.ordersDailyCoins();
        return caps.isEmpty() ? 0 : caps.get(Math.min(caps.size(), ServerStage.get(server)) - 1);
    }

    /** Сколько шпор игрок ещё может заработать сегодня (общий дневной лимит). */
    public static int coinsLeft(ServerPlayer p) {
        today(p.server); // новый день — новый счёт
        return Math.max(0, cap(p.server) - progress(p).coins());
    }

    /** Заплатить не за заказ, но в счёт дневного лимита. false — лимита не хватает или монет в игре нет: не заплачено ничего. */
    public static boolean earn(ServerPlayer p, int spurs) {
        if (coinsLeft(p) < spurs || !Coins.give(p, spurs)) return false;
        p.setData(OrdersRegistry.PROGRESS, progress(p).earned(spurs));
        return true;
    }

    /** Кнопка заказа: сдать собранное или охоту, взять посылку. */
    static void act(ServerPlayer p, String id) {
        Desk desk = DESKS.get(p.getUUID());
        if (desk == null || p.position().distanceTo(desk.at()) > REACH) return;
        if (id.equals(FactoryOrders.BUTTON)) FactoryOrders.hand(p); // заводской заказ: сдать часть партии
        else if (!press(p, id)) return;
        PacketDistributor.sendToPlayer(p, state(p, desk.elder()));
    }

    /** Что игрок уже сдал сегодня. */
    public static java.util.Set<String> done(ServerPlayer p) {
        return java.util.Set.copyOf(progress(p).done());
    }

    /** Сдать заказ автору в лапы (Р3, житель): то же, что кнопка на доске, только без доски. true — сдан этим нажатием. */
    public static boolean handIn(ServerPlayer p, String id) {
        if (!VivaConfig.ordersEnabled() || progress(p).done().contains(id) || takenBy(p, id) != null) return false;
        press(p, id);
        return progress(p).done().contains(id);
    }

    /** @return true — экран нужно обновить */
    static boolean press(ServerPlayer p, String id) {
        Order o = today(p).stream().filter(x -> x.id().equals(id)).findFirst().orElse(null);
        if (o == null) return true; // день сменился при открытом экране — покажем новый набор
        OrderProgress pr = progress(p);
        if (pr.done().contains(id) || takenBy(p, id) != null) return true; // общая доска: сдал другой (и в тот же тик — он раньше)
        if (o.type() == Order.Type.DELIVER) {
            BlockPos to = o.destination(p.server);
            OrdersData d = OrdersData.get(p.server);
            OrdersData.Far far = d.far.get(id);
            if (far != null && far.done.containsKey(p.getUUID())) return true;
            int roll = far != null ? far.roll : d.roll;
            if (to == null || p.getInventory().contains(s -> ParcelItem.isFor(s, id, roll))) return false;
            ItemStack parcel = ParcelItem.of(o, roll, to);
            if (!p.getInventory().add(parcel)) p.drop(parcel, false);
            if (far == null && isLong(p.server, o)) d.far.put(id, far = new OrdersData.Far(d.day + VivaConfig.ordersLongDays(), roll));
            if (far != null) {
                far.taken.add(p.getUUID());
                d.setDirty();
            }
            p.setData(OrdersRegistry.PROGRESS, pr.withCount(id, 1));
            return true;
        }
        if (have(p, o, pr) < o.count()) return true;
        if (o.type() == Order.Type.BRING) {
            int left = o.count();
            Inventory inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
                ItemStack s = inv.getItem(i);
                if (!o.wants(s)) continue;
                int take = Math.min(left, s.getCount());
                s.shrink(take);
                left -= take;
            }
        }
        finish(p, o);
        return true;
    }

    /** Посылка в руке: рядом с местом — сдана. */
    static void deliver(ServerPlayer p, ItemStack stack) {
        List<Order> today = today(p.server);
        OrderProgress pr = progress(p);
        OrdersData d = OrdersData.get(p.server);
        // дальняя — из любого набора, пока не вышел срок; свою второй раз не сдать
        String far = d.far.keySet().stream().filter(id -> ParcelItem.isFor(stack, id, d.far.get(id).roll)).findFirst().orElse(null);
        Order o = far != null ? d.far.get(far).done.containsKey(p.getUUID()) ? null : pool().get(far)
                : today.stream().filter(x -> ParcelItem.isFor(stack, x.id(), d.roll) && !pr.done().contains(x.id())).findFirst().orElse(null);
        String by = o == null ? null : takenBy(p, o.id());
        if (by != null) { // общая доска: другой донёс раньше — посылка больше не нужна
            stack.shrink(1);
            p.displayClientMessage(Component.translatable("vivacore.orders.parcel.taken", by), true);
            return;
        }
        BlockPos to = o == null ? null : o.destination(p.server);
        if (to == null) {
            stack.shrink(1);
            p.displayClientMessage(Component.translatable("vivacore.orders.parcel.late"), true);
            return;
        }
        if (p.level().dimension() != Level.OVERWORLD) {
            p.displayClientMessage(Component.translatable("vivacore.orders.parcel.world"), true);
            return;
        }
        double dist = Math.hypot(p.getX() - to.getX(), p.getZ() - to.getZ());
        if (dist > VivaConfig.ordersDeliverRadius()) {
            p.displayClientMessage(Component.translatable("vivacore.orders.parcel.far", (int) dist, to.getX(), to.getZ()), true);
            return;
        }
        stack.shrink(1);
        finish(p, o);
    }

    private static void finish(ServerPlayer p, Order o) {
        OrderProgress pr = progress(p);
        OrdersData d = OrdersData.get(p.server);
        if (VivaConfig.ordersShared() && d.today.contains(o.id())) { // общая доска: первый сдавший — до шпор, чтобы второй в тот же тик не прошёл
            d.doneBy.put(o.id(), p.getUUID());
            d.doneName.put(o.id(), p.getGameProfile().getName());
            d.setDirty();
        }
        OrdersData.Far far = d.far.get(o.id());
        if (far != null) {
            far.done.put(p.getUUID(), new OrdersData.Done(p.getGameProfile().getName(), d.day));
            d.setDirty();
        }
        int pay = Math.clamp(cap(p.server) - pr.coins(), 0, o.spurs());
        if (!Coins.give(p, pay)) pay = 0;
        OrderProgress next = pr.finish(o.id(), pay);
        p.setData(OrdersRegistry.PROGRESS, o.gift() ? next.gave(o.id()) : next);
        p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.4f);
        Component name = Component.translatable("vivacore.orders." + o.id());
        p.sendSystemMessage(pay > 0 ? Component.translatable("vivacore.orders.done", name, pay) : Component.translatable("vivacore.orders.done.no_coins", name));
        dev.rezus.vivacore.village.Reputation.orderDone(p);
        dev.rezus.vivacore.zhiva.ZhivaCloseness.deed(p);
        finished.accept(p, o);
    }

    // ---------------------------------------------------------------- охота

    public static void onDeath(LivingDeathEvent e) {
        var dead = e.getEntity();
        if (dead.level().isClientSide() || dead instanceof Player || !VivaConfig.ordersEnabled()) return;
        if (pool().values().stream().noneMatch(o -> o.hunts(dead.getType()))) return;
        ServerPlayer p = KnowledgePages.killer(dead, e.getSource());
        if (p == null) return;
        for (Order o : today(p)) {
            if (!o.hunts(dead.getType()) || takenBy(p, o.id()) != null) continue;
            OrderProgress pr = progress(p);
            int n = pr.count().getOrDefault(o.id(), 0) + 1;
            if (n > o.count() || pr.done().contains(o.id())) continue;
            p.setData(OrdersRegistry.PROGRESS, pr.withCount(o.id(), n));
            p.displayClientMessage(Component.translatable(n == o.count() ? "vivacore.orders.kill.ready" : "vivacore.orders.kill",
                    Component.translatable("vivacore.orders." + o.id()), n, o.count()), true);
        }
    }
}
