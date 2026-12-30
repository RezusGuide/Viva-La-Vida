package dev.rezus.vivacore.orders;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.events.Defence;
import dev.rezus.vivacore.shop.Coins;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.village.Reputation;
import dev.rezus.vivacore.village.Village;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Заводской заказ деревни (заметка 37, п. 5): одна большая партия на весь сервер и на несколько дней — то, что делают машины. Сдают частями,
 * счёт общий. Платят в конце и каждому по вкладу, а не тому, кто принёс последний ящик: {@code coins} — за всю партию, {@code bonus} — премия
 * за целую. Не успели — за сданное платят ту же цену за штуку, без премии. Кого не было на сервере, тот получит своё при входе. Дневной лимит
 * шпор сюда не входит: сумма и так одна на всех и раз в несколько дней. Условия — {@link FactoryOrder}, состояние — {@link FactoryData}.
 */
public final class FactoryOrders {
    private FactoryOrders() {}

    /** Вместо id заказа в кнопке доски. */
    public static final String BUTTON = "@factory";
    static final int DAY = 24000;
    /** Внёс не меньше такой доли сданного, в процентах, — это доброе дело: репутация и «выполнено всего». */
    private static final int DEED = 10;
    /** Начинать само. На сервере тестов — нет. */
    static boolean auto = !net.neoforged.neoforge.gametest.GameTestHooks.isGametestServer();

    /** Кто и сколько внёс. */
    public record Name(String name, int amount) {
        public Component title() {
            return name.isEmpty() ? Component.translatable("vivacore.project.people.auto") : Component.literal(name);
        }
    }

    static void register(IEventBus bus) {
        bus.addListener((AddReloadListenerEvent e) -> e.addListener(new FactoryOrder.Loader()));
        bus.addListener((ServerTickEvent.Post e) -> {
            MinecraftServer s = e.getServer();
            if (auto && s.getTickCount() % 20 == 0 && VivaConfig.ordersEnabled() && Village.point(s) != null) tick(s, s.getPlayerList().getPlayers().stream().map(Entity::getUUID).toList(), Defence.fighting(s), 20);
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) pay(p);
        });
    }

    // ---------------------------------------------------------------- ход

    /**
     * Время идёт, только пока кто-то играет: ночью пустой сервер срок не съедает. Идёт оборона — срок стоит, и новый заказ не появляется.
     * @param here кто сейчас на сервере
     */
    static void tick(MinecraftServer server, List<UUID> here, boolean fight, int ticks) {
        FactoryData d = FactoryData.get(server);
        if (here.isEmpty() || d.off) return;
        if (d.order != null && d.played.addAll(here)) d.setDirty();
        if (fight) return;
        if (d.order != null) {
            d.left -= ticks;
            if (d.left <= 0) close(server, false);
        } else if (d.rest > 0) {
            d.rest -= ticks;
        } else {
            String next = pick(server, d);
            if (next == null) d.rest = 1200; // просить нечего: стадия рано или модов нет — посмотрим через минуту
            else start(server, next);
        }
        d.setDirty();
    }

    /** Что просить теперь: по стадии, не то же, что в прошлый раз, если есть другое. */
    @Nullable
    private static String pick(MinecraftServer server, FactoryData d) {
        int stage = ServerStage.get(server);
        List<String> can = new ArrayList<>();
        FactoryOrder.all().forEach((id, o) -> {
            if (o.stage() <= stage && o.possible()) can.add(id);
        });
        if (can.size() > 1) can.remove(d.last);
        return can.isEmpty() ? null : can.get(server.overworld().random.nextInt(can.size()));
    }

    static void start(MinecraftServer server, String id) {
        FactoryData d = FactoryData.get(server);
        FactoryOrder o = FactoryOrder.all().get(id);
        d.id = id;
        d.order = o;
        d.have = 0;
        d.left = (long) o.days() * DAY;
        d.rest = 0;
        d.givers.clear();
        d.machines = 0;
        d.played.clear();
        d.setDirty();
        tell(server, Component.translatable("vivacore.orders.factory.started", title(id), o.days()));
        VivaCore.LOGGER.info("Viva Core: заводской заказ {} — {} × {}", id, o.item(), o.count());
    }

    /**
     * Принять до {@code amount} штук в общий счёт. Лишнего не берёт: сверх партии — ноль. Последняя штука закрывает заказ.
     * @param who чей это вклад; null — сдала машина, а чья, неизвестно
     * @return сколько принято
     */
    static int take(MinecraftServer server, int amount, @Nullable UUID who, String name) {
        FactoryData d = FactoryData.get(server);
        if (d.order == null || d.off) return 0;
        int n = Math.min(amount, d.order.count() - d.have);
        if (n <= 0) return 0;
        d.have += n;
        if (who == null) {
            d.machines += n;
        } else {
            FactoryData.Giver g = d.givers.computeIfAbsent(who, k -> new FactoryData.Giver(name, 0));
            g.name = name;
            g.amount += n;
        }
        d.setDirty();
        if (d.have >= d.order.count()) close(server, true);
        return n;
    }

    /** Кнопка «Отдать»: всё подходящее из сумки, но не больше, чем осталось. */
    static void hand(ServerPlayer p) {
        FactoryData d = FactoryData.get(p.server);
        FactoryOrder o = d.order;
        if (o == null || d.off || !sees(p)) return;
        String id = d.id;
        int n = Math.min(mine(p, o), o.count() - d.have), left = n;
        if (n <= 0) return;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!o.wants(s)) continue;
            int k = Math.min(left, s.getCount());
            s.shrink(k);
            left -= k;
        }
        inv.setChanged();
        take(p.server, n, p.getUUID(), p.getGameProfile().getName()); // после сумки: последняя часть сразу платит, и шпорам нужно место
        if (d.order != null) p.displayClientMessage(Component.translatable("vivacore.orders.factory.given", n, d.have, o.count()), true);
        VivaCore.LOGGER.info("Viva Core: заводской заказ {} — {} сдал {}", id, p.getGameProfile().getName(), n);
    }

    /** Возьмёт ли доска такое сейчас: сколько из стопки. */
    static int room(MinecraftServer server, ItemStack s) {
        FactoryData d = FactoryData.get(server);
        return d.order == null || d.off || !d.order.wants(s) ? 0 : Math.min(s.getCount(), d.order.count() - d.have);
    }

    private static int mine(ServerPlayer p, FactoryOrder o) {
        int n = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (o.wants(inv.getItem(i))) n += inv.getItem(i).getCount();
        return n;
    }

    /** Кому деревня заказов не показывает, тому и этот — тоже. */
    private static boolean sees(ServerPlayer p) {
        return VivaConfig.ordersEnabled() && Reputation.orders(p, 2) > 0;
    }

    // ---------------------------------------------------------------- конец и плата

    /**
     * Партия собрана или срок вышел: вклад каждого становится платой, доска отдыхает. Сданное неизвестно чьими машинами оплачено тоже:
     * его доля — поровну всем, кто играл, пока шёл заказ.
     */
    static void close(MinecraftServer server, boolean full) {
        FactoryData d = FactoryData.get(server);
        FactoryOrder o = d.order;
        if (o == null) return;
        String id = d.id;
        int have = d.have;
        int all = (int) ((long) o.coins() * have / o.count()) + (full ? o.bonus() : 0);
        Map<UUID, FactoryData.Giver> parts = new LinkedHashMap<>(d.givers), even = new LinkedHashMap<>();
        for (UUID who : d.played) even.put(who, new FactoryData.Giver("", 1));
        if (d.machines > 0 && !even.isEmpty()) parts.put(Util.NIL_UUID, new FactoryData.Giver("", d.machines));
        Map<UUID, Integer> coins = shares(parts, all);
        Integer common = coins.remove(Util.NIL_UUID);
        if (common != null) shares(even, common).forEach((who, n) -> coins.merge(who, n, Integer::sum));
        coins.forEach((who, n) -> {
            FactoryData.Giver g = d.givers.get(who);
            int gave = g == null ? 0 : g.amount;
            d.debts.computeIfAbsent(who, k -> new ArrayList<>()).add(new FactoryData.Debt(id, gave, n, gave > 0 && (long) gave * 100 >= (long) have * DEED, full));
        });
        d.id = "";
        d.order = null;
        d.last = id;
        d.have = 0;
        d.left = 0;
        d.rest = (long) o.rest() * DAY;
        d.givers.clear();
        d.machines = 0;
        d.played.clear();
        d.setDirty();
        tell(server, full ? Component.translatable("vivacore.orders.factory.finished", title(id))
                : have > 0 ? Component.translatable("vivacore.orders.factory.late", title(id), have, o.count())
                : Component.translatable("vivacore.orders.factory.empty", title(id)));
        VivaCore.LOGGER.info("Viva Core: заводской заказ {} закрыт — {} из {}", id, have, o.count());
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) pay(p);
    }

    /** Поделить по вкладу без потерь: доли вниз, оставшиеся шпоры по одной — тем, у кого отброшено больше. */
    static Map<UUID, Integer> shares(Map<UUID, FactoryData.Giver> givers, int coins) {
        long all = givers.values().stream().mapToLong(g -> g.amount).sum();
        Map<UUID, Integer> out = new LinkedHashMap<>();
        if (all == 0) return out;
        int left = coins;
        for (var e : givers.entrySet()) {
            int n = (int) ((long) coins * e.getValue().amount / all);
            out.put(e.getKey(), n);
            left -= n;
        }
        List<UUID> order = new ArrayList<>(givers.keySet());
        order.sort(Comparator.comparingLong((UUID k) -> -((long) coins * givers.get(k).amount % all)));
        for (int i = 0; i < left; i++) out.merge(order.get(i), 1, Integer::sum);
        return out;
    }

    /** Отдать игроку всё, что ему должны за закрытые заказы. */
    static void pay(ServerPlayer p) {
        FactoryData d = FactoryData.get(p.server);
        List<FactoryData.Debt> list = d.debts.remove(p.getUUID());
        if (list == null) return;
        d.setDirty();
        for (FactoryData.Debt x : list) {
            boolean coins = x.coins() > 0 && Coins.give(p, x.coins());
            if (x.amount() == 0) {
                if (coins) p.sendSystemMessage(Component.translatable("vivacore.orders.factory.paid.machines", title(x.order()), x.coins()));
                continue;
            }
            p.sendSystemMessage(coins ? Component.translatable("vivacore.orders.factory.paid", title(x.order()), x.amount(), x.coins())
                    : Component.translatable("vivacore.orders.factory.thanks", title(x.order()), x.amount()));
            if (!x.deed()) continue;
            Reputation.orderDone(p);
            OrderProgress pr = p.getData(OrdersRegistry.PROGRESS);
            p.setData(OrdersRegistry.PROGRESS, pr.withTotal(pr.total() + 1));
        }
        p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.4f);
    }

    static Component title(String id) {
        return Component.translatable("vivacore.orders.factory." + id);
    }

    private static void tell(MinecraftServer server, Component line) {
        server.getPlayerList().broadcastSystemMessage(line, false);
    }

    // ---------------------------------------------------------------- доска

    /** Заказ для доски: ни одного или один. */
    static List<OrdersNetwork.Factory> view(ServerPlayer p) {
        FactoryData d = FactoryData.get(p.server);
        FactoryOrder o = d.order;
        if (o == null || d.off || !sees(p)) return List.of();
        FactoryData.Giver own = d.givers.get(p.getUUID());
        return List.of(new OrdersNetwork.Factory(d.id, o.item(), o.count(), d.have, Defence.fighting(p.server) ? 0 : days(d), o.coins(), o.bonus(), Math.min(mine(p, o), o.count() - d.have),
                own == null ? 0 : own.amount, top(d)));
    }

    /** Осталось дней, считая текущий. */
    static int days(FactoryData d) {
        return (int) Math.max(1, (d.left + DAY - 1) / DAY);
    }

    /** Кто сколько внёс, больший вклад — первым. Пустое имя — машины, чьи — неизвестно. */
    private static List<Name> top(FactoryData d) {
        List<Name> out = new ArrayList<>();
        d.givers.values().forEach(g -> out.add(new Name(g.name, g.amount)));
        if (d.machines > 0) out.add(new Name("", d.machines));
        out.sort(Comparator.comparingInt(n -> -n.amount()));
        return out;
    }

    // ---------------------------------------------------------------- оператор

    /** /viva admin board factory [start &lt;id&gt; | end | off | on]. */
    static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("factory").executes(FactoryOrders::status)
                .then(Commands.literal("start").then(Commands.argument("id", StringArgumentType.word())
                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(FactoryOrder.all().keySet(), b)).executes(ctx -> {
                            String id = StringArgumentType.getString(ctx, "id");
                            FactoryData d = FactoryData.get(ctx.getSource().getServer());
                            if (!FactoryOrder.all().containsKey(id) || !FactoryOrder.all().get(id).possible() || d.order != null) {
                                ctx.getSource().sendFailure(Component.translatable("vivacore.orders.factory.command." + (d.order != null ? "busy" : "unknown")));
                                return 0;
                            }
                            start(ctx.getSource().getServer(), id);
                            return status(ctx);
                        })))
                .then(Commands.literal("end").executes(ctx -> {
                    close(ctx.getSource().getServer(), false);
                    return status(ctx);
                }))
                .then(Commands.literal("off").executes(ctx -> toggle(ctx, true)))
                .then(Commands.literal("on").executes(ctx -> toggle(ctx, false)));
    }

    /** Остановить: счёт и срок замирают, ничего не пропадает. */
    private static int toggle(CommandContext<CommandSourceStack> ctx, boolean off) {
        FactoryData d = FactoryData.get(ctx.getSource().getServer());
        d.off = off;
        d.setDirty();
        return status(ctx);
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        FactoryData d = FactoryData.get(ctx.getSource().getServer());
        FactoryOrder o = d.order;
        ctx.getSource().sendSuccess(() -> o == null ? Component.translatable("vivacore.orders.factory.command.none", (d.rest + DAY - 1) / DAY)
                : Component.translatable("vivacore.orders.factory.command.row", title(d.id), o.item(), d.have, o.count(), days(d)), false);
        if (d.off) ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.orders.factory.command.off"), false);
        for (Name n : top(d)) ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.orders.factory.command.giver", n.title(), n.amount()), false);
        return d.have;
    }
}
