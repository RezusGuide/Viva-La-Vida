package dev.rezus.vivacore.companion;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.compat.BoryaBridge;
import dev.rezus.vivacore.compat.BoryaBridge.Cat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Встретились личные коты двух игроков — один говорит о другом, второй через пару секунд отвечает. Тексты — lang,
 * ключи {@code vivacore.companion.meet.N} и {@code .reply.N}: %1$s — имя другого кота, %2$s — ник его хозяина.
 * Номера теста в заметке «09 Тесты» пока нет.
 */
public final class CatChatter {
    private CatChatter() {}

    public static final int MEET_LINES = 12;
    public static final int REPLY_LINES = 8;
    private static final int CHECK_TICKS = 20;

    /** Пара хозяев, порядок не важен. */
    record Pair(UUID a, UUID b) {
        static Pair of(UUID x, UUID y) {
            return x.compareTo(y) <= 0 ? new Pair(x, y) : new Pair(y, x);
        }
    }

    private record Reply(long at, Cat speaker, Cat about) {}

    /** Когда пара может заговорить снова (тик сервера). */
    private static final Map<Pair, Long> NEXT = new HashMap<>();
    private static final List<Reply> REPLIES = new ArrayList<>();
    private static Boolean present;

    public static void onServerTick(ServerTickEvent.Post event) {
        if (present == null) present = ModList.get().isLoaded(BoryaBridge.MOD_ID);
        if (!present || !VivaConfig.catChatterEnabled()) return;
        MinecraftServer server = event.getServer();
        long now = server.getTickCount();
        if (!REPLIES.isEmpty()) answer(server, now);
        if (now % CHECK_TICKS != 0 || server.getPlayerList().getPlayerCount() < 2) return;
        Map<UUID, Cat> cats = new HashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            for (Mob e : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(VivaConfig.catChatterHearRange()), BoryaBridge::isCat)) {
                Cat c = BoryaBridge.cat(e);
                if (c != null) cats.putIfAbsent(e.getUUID(), c);
            }
        }
        List<Cat> list = new ArrayList<>(cats.values());
        for (int i = 0; i < list.size(); i++) {
            for (int j = i + 1; j < list.size(); j++) {
                Cat a = list.get(i), b = list.get(j);
                RandomSource r = a.entity().getRandom();
                if (!canTalk(a, b) || !tryMeet(a.owner(), b.owner(), now)) continue;
                boolean first = r.nextBoolean();
                Cat speaker = first ? a : b, about = first ? b : a;
                if (say(server, speaker, about, "meet", MEET_LINES)) {
                    REPLIES.add(new Reply(now + VivaConfig.catChatterReplyTicks(), about, speaker));
                }
            }
        }
    }

    /** Оба живы, не дерутся, рядом и видят друг друга. */
    static boolean canTalk(Cat a, Cat b) {
        Mob x = a.entity(), y = b.entity();
        return x.level() == y.level() && x.isAlive() && y.isAlive() && x.getTarget() == null && y.getTarget() == null
                && x.distanceTo(y) <= VivaConfig.catChatterRange() && x.hasLineOfSight(y);
    }

    /** Разные хозяева и пара молчала достаточно долго; да — отсчёт начинается заново. */
    static boolean tryMeet(UUID ownerA, UUID ownerB, long now) {
        if (ownerA.equals(ownerB)) return false;
        Pair pair = Pair.of(ownerA, ownerB);
        Long next = NEXT.get(pair);
        if (next != null && now < next) return false;
        NEXT.put(pair, now + VivaConfig.catChatterCooldownSeconds() * 20L);
        return true;
    }

    private static void answer(MinecraftServer server, long now) {
        for (Reply r : List.copyOf(REPLIES)) {
            if (now < r.at) continue;
            REPLIES.remove(r);
            if (!r.speaker.entity().isRemoved() && canTalk(r.speaker, r.about)) say(server, r.speaker, r.about, "reply", REPLY_LINES);
        }
    }

    /** Строка в чат всем, кто рядом с говорящим; коты смотрят друг на друга. */
    private static boolean say(MinecraftServer server, Cat speaker, Cat about, String kind, int lines) {
        ServerPlayer owner = server.getPlayerList().getPlayer(about.owner());
        if (owner == null) return false;
        Mob cat = speaker.entity();
        cat.getLookControl().setLookAt(about.entity());
        Component line = line(speaker.name(), kind, 1 + cat.getRandom().nextInt(lines), about.name(), owner.getGameProfile().getName());
        double range = VivaConfig.catChatterHearRange();
        for (ServerPlayer p : ((ServerLevel) cat.level()).players()) {
            if (p.distanceTo(cat) <= range) p.sendSystemMessage(line);
        }
        return true;
    }

    static Component line(String speaker, String kind, int n, String otherCat, String otherOwner) {
        return Component.empty()
                .append(Component.literal(speaker).withStyle(ChatFormatting.GOLD))
                .append(Component.literal(" » ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.translatable("vivacore.companion." + kind + "." + n, otherCat, otherOwner));
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        reset();
    }

    static void reset() {
        NEXT.clear();
        REPLIES.clear();
    }
}
