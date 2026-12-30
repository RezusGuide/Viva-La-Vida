package dev.rezus.vivacore.village.npc;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.orders.Order;
import dev.rezus.vivacore.orders.Orders;
import dev.rezus.vivacore.village.Builds;
import dev.rezus.vivacore.village.Reputation;
import dev.rezus.vivacore.village.VillageNetwork;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;

/**
 * Разговор с жителем (Р3): ПКМ — окно с портретом, как у старосты. Приветствие (обычное, другу, холодное; во время стройки — о беде; после сданной
 * просьбы — спасибо; на 3 и 5 сердец — история и вещь на память), «Что делаешь?» — по делу, «Твоя просьба» — заказ дня, автор которого он,
 * «Это тебе» — подарок из руки. «Чужак» и «Изгой» — молчит и смотрит мимо. Слова — {@code vivacore.resident.<кто>.…}, варианты {@code .1}–{@code .3},
 * подряд один и тот же не звучит.
 */
public final class Talks {
    private Talks() {}

    /** Дальше этого окно не отвечает: житель ушёл, а окно осталось. */
    private static final double REACH = 6;
    /** Распорядок, у которого есть слова у каждого жителя. */
    private static final Set<Deed> SCHEDULE = Set.of(Deed.EXERCISE, Deed.SHOPPING, Deed.WALK, Deed.EVENING, Deed.SLEEP);
    /** Последний вариант: игрок|житель|случай → номер. Только в памяти: после перезапуска можно и повторить. */
    private static final Map<String, Integer> LAST = new HashMap<>();
    private static Set<String> keys;

    /** ПКМ по жителю. Старосте — своё окно ({@code Elder}). */
    static void open(ServerPlayer p, Resident r) {
        if (r.who().equals(Smith.ID)) { // у кузнеца свой разговор
            Smith.open(p, r);
            return;
        }
        VillageNetwork.residentTalk(p, r.getId(), r.who(), title(p, r), hello(p, r), options(p, r));
    }

    /** Выбор в окне. */
    public static void ask(ServerPlayer p, int entity, String option) {
        Entity e = p.serverLevel().getEntity(entity);
        if (!(e instanceof Resident r) || r.distanceTo(p) > REACH || !Population.owns(r)) return;
        if (r.who().equals(Smith.ID)) {
            r.life().talk(p);
            Smith.ask(p, r, option);
            return;
        }
        if (silent(p)) return;
        r.life().talk(p);
        Component line = switch (option) {
            case "doing" -> doing(p, r);
            case "order" -> order(p, r);
            case "gift" -> gift(p, r);
            case "live" -> Moves.live(p, r);
            case "leave" -> Moves.leave(p, r);
            default -> null;
        };
        if (line != null) VillageNetwork.residentTalk(p, r.getId(), r.who(), title(p, r), line, options(p, r));
    }

    /** «Чужак» и «Изгой»: жители молчат. */
    static boolean silent(ServerPlayer p) {
        return Reputation.enabled() && Reputation.level(p).ordinal() <= Reputation.Level.STRANGER.ordinal();
    }

    private static Component title(ServerPlayer p, Resident r) {
        int hearts = Friends.get(p.server).bond(p.getUUID(), r.who()).hearts();
        return r.getDisplayName().copy().append("   ").append(Component.translatable("vivacore.resident.hearts", hearts).withStyle(ChatFormatting.GRAY));
    }

    private static List<String> options(ServerPlayer p, Resident r) {
        if (silent(p)) return List.of();
        List<String> out = new ArrayList<>(List.of("doing", "order"));
        if (!p.getMainHandItem().isEmpty()) out.add("gift");
        Moves.options(p, r, out);
        return out;
    }

    // ---------------------------------------------------------------- реплики

    static Component hello(ServerPlayer p, Resident r) {
        String who = r.who();
        if (silent(p)) return say(p, "", "silent");
        Friends f = Friends.get(p.server);
        Friends.Bond b = f.bond(p.getUUID(), who);
        Component story = story(p, who, b, f);
        if (story != null) return story;
        if (b.thanks) {
            b.thanks = false;
            f.setDirty();
            return say(p, who, "order.thanks");
        }
        Component trouble = Builds.voice(p.server, who);
        if (trouble != null) return trouble;
        if (Builds.smithyWorks(p.server) && has(who, "smith") && p.getRandom().nextInt(3) == 0) return say(p, who, "smith"); // о кузнеце
        if (b.hearts() >= 3 && has(who, "hello.friend")) return say(p, who, "hello.friend");
        if (Reputation.level(p) == Reputation.Level.COLD && has(who, "hello.cold")) return say(p, who, "hello.cold");
        if (dev.rezus.vivacore.village.NewYear.active(p.server) && has(who, "newyear")) return say(p, who, "newyear");
        return say(p, who, "hello");
    }

    static Component doing(ServerPlayer p, Resident r) {
        return say(p, r.who(), doingKey(r.who(), r.life().deed()));
    }

    /** Слова о деле: личные дела и распорядок — свои; обед — как обедает; в гостях — «сидит»; остальное — как вечером. */
    static String doingKey(String who, @Nullable Deed d) {
        if (d == null) return "doing.evening";
        boolean personal = Residents.file(who).personal().stream().anyMatch(c -> c.deed() == d);
        if ((personal || SCHEDULE.contains(d)) && has(who, "doing." + d.id())) return "doing." + d.id();
        return switch (d) {
            case MEAL -> "feel.meal";
            case VISIT -> "visit.chat";
            default -> "doing.evening";
        };
    }

    /**
     * Просьба этого жителя среди заказов дня: сдана сегодня — «уже»; собрано всё — сдаётся ему в лапы, и он благодарит; иначе — какая; нет — «ничего
     * не надо».
     */
    static Component order(ServerPlayer p, Resident r) {
        String who = r.who();
        Friends f = Friends.get(p.server);
        Friends.Bond b = f.bond(p.getUUID(), who);
        List<String> mine = Residents.file(who).orders();
        if (b.doneDay == day(p) && mine.contains(b.done) && has(who, "order.done")) return say(p, who, "order.done");
        List<Order> asks = Orders.today(p).stream().filter(o -> mine.contains(o.id())).toList();
        // собрано — забирает; посылку (DELIVER) он даёт сам, когда о ней спросят
        if (asks.stream().anyMatch(o -> o.type() != Order.Type.DELIVER && Orders.handIn(p, o.id()))) {
            b.thanks = false; // Orders.finished → orderDone: дружба уже прибавлена; спасибо — сейчас, а не при следующей встрече
            f.setDirty();
            r.feel(Emotion.HAPPY);
            Component thanks = say(p, who, "order.thanks");
            Component story = story(p, who, b, f);
            return story == null ? thanks : thanks.copy().append("\n\n").append(story);
        }
        var done = Orders.done(p);
        for (Order o : asks) {
            if (done.contains(o.id())) continue;
            if (o.type() == Order.Type.DELIVER) Orders.handIn(p, o.id()); // вот посылка — отнеси
            return say(p, who, "order.ask", Component.translatable("vivacore.orders." + o.id()));
        }
        return say(p, who, "order.none");
    }

    /** Чьи сегодняшние просьбы: утром он несёт их к доске. */
    static boolean asksToday(ServerLevel level, String who) {
        List<String> mine = Residents.file(who).orders();
        if (mine.isEmpty() || !dev.rezus.vivacore.VivaConfig.ordersEnabled()) return false;
        for (Order o : Orders.today(level.getServer())) if (mine.contains(o.id())) return true;
        return false;
    }

    /** Кто автор каждого заказа — клиенту, для лиц на доске. */
    public static java.util.Map<String, String> authors() {
        java.util.Map<String, String> out = new HashMap<>();
        for (String who : Residents.ids()) for (String id : Residents.file(who).orders()) out.putIfAbsent(id, who);
        return out;
    }

    /** Подарок из руки: раз в день; любимое — больше дружбы. Прошли порог 3 или 5 — тут же история и вещь на память. */
    static Component gift(ServerPlayer p, Resident r) {
        String who = r.who();
        ItemStack hand = p.getMainHandItem();
        if (hand.isEmpty()) return null;
        Friends f = Friends.get(p.server);
        Friends.Bond b = f.bond(p.getUUID(), who);
        if (b.giftDay == day(p)) return say(p, who, "gift.enough");
        boolean love = loves(who, hand);
        if (!love && precious(hand)) return Component.translatable("vivacore.resident.gift.keep", hand.getHoverName()); // не за подарок: вежливо не берёт
        if (!p.getAbilities().instabuild) hand.shrink(1);
        b.giftDay = day(p);
        int was = b.hearts();
        b.points += love ? ResidentConfig.get(ResidentConfig.FRIEND_LOVE) : ResidentConfig.get(ResidentConfig.FRIEND_GIFT);
        f.setDirty();
        r.feel(Emotion.HAPPY);
        Component line = say(p, who, love ? "gift.love" : "gift.fine");
        if (b.hearts() > was) heart(p, r, b.hearts());
        Component story = story(p, who, b, f);
        return story == null ? line : line.copy().append("\n\n").append(story);
    }

    /** Инструмент, оружие, броня, вещь с чарами: в подарок случайно сунуть легко, отдавать — жалко. */
    static boolean precious(ItemStack s) {
        return s.isDamageableItem() || s.has(net.minecraft.core.component.DataComponents.TOOL) || s.getItem() instanceof net.minecraft.world.item.ArmorItem
                || s.isEnchanted() || !s.getOrDefault(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).isEmpty();
    }

    /** Сданная просьба: автор рад, дружба растёт, при встрече скажет спасибо. Зовёт {@code Builds} из {@code Orders.finished}. */
    public static void orderDone(ServerPlayer p, Order o) {
        String who = author(o.id());
        if (who == null) return;
        Friends f = Friends.get(p.server);
        Friends.Bond b = f.bond(p.getUUID(), who);
        int was = b.hearts();
        b.points += ResidentConfig.get(ResidentConfig.FRIEND_ORDER);
        b.thanks = true;
        b.doneDay = day(p);
        b.done = o.id();
        f.setDirty();
        Resident r = Population.find(p.serverLevel(), who);
        if (b.hearts() > was && r != null) heart(p, r, b.hearts());
    }

    /** Кто просит: житель, в чьём файле этот заказ. null — ничей. */
    @Nullable
    public static String author(String order) {
        for (String who : Residents.ids()) if (Residents.file(who).orders().contains(order)) return who;
        return null;
    }

    /** Сколько сердец у игрока с этим жителем. */
    public static int hearts(ServerPlayer p, String who) {
        return Friends.get(p.server).bond(p.getUUID(), who).hearts();
    }

    /** История на 3 и 5 сердец — один раз, с вещью на память. null — рассказывать нечего. */
    @Nullable
    private static Component story(ServerPlayer p, String who, Friends.Bond b, Friends f) {
        int h = b.hearts();
        for (int at : new int[]{3, 5}) {
            int bit = at == 3 ? 1 : 2;
            if (h < at || (b.told & bit) != 0 || !known("vivacore.resident." + who + ".story." + at)) continue; // истории ещё нет — расскажет, когда появится
            b.told |= bit;
            f.setDirty();
            keepsake(p, who, at == 3 ? ".3" : "");
            return Component.translatable("vivacore.resident." + who + ".story." + at);
        }
        return null;
    }

    private static void keepsake(ServerPlayer p, String who, String suffix) {
        String base = "vivacore.resident." + who + ".keepsake" + suffix;
        ItemStack s = new ItemStack(Builds.KEEPSAKE.get());
        s.set(DataComponents.ITEM_NAME, Component.translatable(base));
        s.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable(base + ".lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC))));
        s.set(DataComponents.RARITY, suffix.isEmpty() ? Rarity.RARE : Rarity.UNCOMMON);
        if (!p.getInventory().add(s)) p.drop(s, false);
        p.displayClientMessage(Component.translatable("vivacore.resident.keepsake.given", Component.translatable("vivacore.resident." + who + ".name"),
                Component.translatable(base)), false);
    }

    private static void heart(ServerPlayer p, Resident r, int hearts) {
        p.displayClientMessage(Component.translatable("vivacore.resident.heart", r.getDisplayName(), hearts), true);
        p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, r.getX(), r.getY() + r.getBbHeight() + 0.3, r.getZ(), 3, 0.3, 0.2, 0.3, 0);
    }

    /** Любимое: id предмета или {@code #тег} из файла жителя. */
    static boolean loves(String who, ItemStack stack) {
        for (String g : Residents.file(who).gifts()) {
            if (g.startsWith("#")) {
                ResourceLocation tag = ResourceLocation.tryParse(g.substring(1));
                if (tag != null && stack.is(TagKey.create(Registries.ITEM, tag))) return true;
            } else {
                ResourceLocation id = ResourceLocation.tryParse(g);
                Item item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
                if (item != null && stack.is(item)) return true;
            }
        }
        return false;
    }

    private static long day(ServerPlayer p) {
        return p.server.overworld().getDayTime() / 24000L;
    }

    // ---------------------------------------------------------------- варианты

    /** Реплика: {@code vivacore.resident.<кто>.<случай>.N}, N — 1..3, не тот же, что прошлый раз. who пустой — общий ключ. */
    private static Component say(ServerPlayer p, String who, String what, Object... args) {
        String base = "vivacore.resident." + (who.isEmpty() ? "" : who + ".") + what;
        int n = 0;
        while (n < 9 && known(base + "." + (n + 1))) n++;
        if (n == 0) return Component.translatable(base, args);
        String key = p.getUUID() + "|" + base;
        int last = LAST.getOrDefault(key, 0), pick;
        if (n == 1) pick = 1;
        else if (last < 1 || last > n) pick = 1 + p.getRandom().nextInt(n);
        else {
            pick = 1 + p.getRandom().nextInt(n - 1); // кроме прошлого
            if (pick >= last) pick++;
        }
        LAST.put(key, pick);
        return Component.translatable(base + "." + pick, args);
    }

    private static boolean has(String who, String what) {
        return known("vivacore.resident." + who + "." + what + ".1") || known("vivacore.resident." + who + "." + what);
    }

    /** Есть ли ключ в языке мода (en_us лежит в jar и на сервере). */
    public static boolean known(String key) {
        if (keys == null) {
            Set<String> k = new HashSet<>();
            try (InputStream in = Talks.class.getResourceAsStream("/assets/" + VivaCore.MOD_ID + "/lang/en_us.json")) {
                if (in != null) {
                    JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                    k.addAll(o.keySet());
                }
            } catch (Exception e) {
                VivaCore.LOGGER.warn("Viva Core: не прочитать en_us.json для реплик жителей", e);
            }
            keys = k;
        }
        return keys.contains(key);
    }
}
