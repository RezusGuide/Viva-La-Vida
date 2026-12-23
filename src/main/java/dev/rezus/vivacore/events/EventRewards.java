package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.Factions;
import dev.rezus.vivacore.builder.Builder;
import dev.rezus.vivacore.knowledge.Feats;
import dev.rezus.vivacore.knowledge.KnowledgePages;
import dev.rezus.vivacore.shop.Coins;
import dev.rezus.vivacore.village.Reputation;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Награда за пережитое событие: кто победил нужное число врагов, с ближайшего утра после конца получает шпоры, страницы и
 * репутацию у старосты. Враг засчитан каждому, кто его ранил. Остановил оператор — награды нет. Числа — {@code events.rewards},
 * docs/knowledge/launch-numbers.md. Номера в «09 Тесты» нет — EventRewardsGameTests.
 */
public final class EventRewards {
    private EventRewards() {}

    private static final String HURT_BY = "vivacore:event_hurt_by";
    /** Утро: событие кончилось на рассвете — награда ждёт уже сегодня. */
    private static final int MORNING = 3000;

    /** событие|врагов|шпор|страниц|репутации. */
    record Row(String kind, int kills, int spurs, int pages, int reputation) {}

    /** Ждёт у старосты: вид события и время мира, с которого отдаёт. */
    record Waiting(String kind, long from) {}

    static final class Data extends SavedData {
        static final String ID = "vivacore_event_rewards";
        private static final Factory<Data> FACTORY = new Factory<>(Data::new, Data::load, null);
        /** номер ивента → игрок → сколько врагов. */
        final Map<Integer, Map<UUID, Integer>> kills = new HashMap<>();
        final Map<UUID, List<Waiting>> waiting = new HashMap<>();

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
        }

        private static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            for (Tag t : tag.getList("kills", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                d.kills.computeIfAbsent(c.getInt("event"), i -> new HashMap<>()).put(c.getUUID("player"), c.getInt("count"));
            }
            for (Tag t : tag.getList("waiting", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                d.waiting.computeIfAbsent(c.getUUID("player"), i -> new ArrayList<>()).add(new Waiting(c.getString("kind"), c.getLong("from")));
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag k = new ListTag(), w = new ListTag();
            kills.forEach((event, by) -> by.forEach((player, count) -> {
                CompoundTag c = new CompoundTag();
                c.putInt("event", event);
                c.putUUID("player", player);
                c.putInt("count", count);
                k.add(c);
            }));
            waiting.forEach((player, list) -> list.forEach(x -> {
                CompoundTag c = new CompoundTag();
                c.putUUID("player", player);
                c.putString("kind", x.kind());
                c.putLong("from", x.from());
                w.add(c);
            }));
            tag.put("kills", k);
            tag.put("waiting", w);
            return tag;
        }
    }

    private static final String EARNED = "event.earned";

    /** Староста уже отблагодарил игрока за пережитое событие. */
    public static boolean earned(ServerPlayer p) {
        return p.getData(dev.rezus.vivacore.VivaRegistries.ZHIVA_MEMORY).said().contains(EARNED);
    }

    public static void register(IEventBus bus) {
        bus.addListener(EventRewards::onDamage);
        bus.addListener(EventPriority.LOWEST, EventRewards::onDeath);
    }

    @Nullable
    static Row row(String kind) {
        for (String line : VivaConfig.eventRewards()) {
            String[] s = line.split("\\|");
            if (s.length == 5 && s[0].trim().equals(kind)) {
                return new Row(kind, Integer.parseInt(s[1].trim()), Integer.parseInt(s[2].trim()), Integer.parseInt(s[3].trim()), Integer.parseInt(s[4].trim()));
            }
        }
        return null;
    }

    /** Враг ли это для такого события. */
    static boolean counts(EventKind kind, LivingEntity e) {
        if (e instanceof Player || !(e.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return false;
        return switch (kind) {
            case FULLMOON, BLOODMOON -> e instanceof Enemy && FullMoonEvent.night(level);
            case ZOMBIE -> e.getPersistentData().getBoolean(ZombieEvent.TAG);
            case OUTBREAK -> Factions.isSporeMob(e) || Factions.isInfected(e);
            default -> false;
        };
    }

    private static boolean wanted(MinecraftServer server, LivingEntity e) {
        for (ActiveEvent a : EventData.get(server).events()) if (counts(a.kind(), e)) return true;
        return false;
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity e = event.getEntity();
        if (e.getServer() == null || EventData.get(e.getServer()).isEmpty()) return;
        ServerPlayer p = Feats.player(event.getSource());
        if (p == null || !wanted(p.server, e)) return;
        CompoundTag data = e.getPersistentData(), by = data.getCompound(HURT_BY);
        by.putBoolean(p.getStringUUID(), true);
        data.put(HURT_BY, by);
    }

    private static void onDeath(LivingDeathEvent event) {
        LivingEntity e = event.getEntity();
        MinecraftServer server = e.getServer();
        if (server == null || EventData.get(server).isEmpty() || !wanted(server, e)) return;
        Set<UUID> who = new HashSet<>();
        for (String id : e.getPersistentData().getCompound(HURT_BY).getAllKeys()) who.add(UUID.fromString(id));
        ServerPlayer last = Feats.player(event.getSource());
        if (last != null) who.add(last.getUUID());
        who.removeIf(id -> Builder.is(server, id));
        if (who.isEmpty()) return;
        for (ActiveEvent a : EventData.get(server).events()) if (counts(a.kind(), e)) for (UUID id : who) kill(server, a, id);
    }

    static void kill(MinecraftServer server, ActiveEvent a, UUID id) {
        Row row = row(a.kind().id);
        if (row == null) return;
        Data d = Data.get(server);
        int n = d.kills.computeIfAbsent(a.id(), i -> new HashMap<>()).merge(id, 1, Integer::sum);
        d.setDirty();
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null && n == row.kills()) p.displayClientMessage(Component.translatable("vivacore.event.reward.ready", n), true);
    }

    /** Событие кончилось. */
    static void ended(MinecraftServer server, ActiveEvent a, EventLogic.End reason) {
        Data d = Data.get(server);
        Map<UUID, Integer> by = d.kills.remove(a.id());
        if (by == null) return;
        d.setDirty();
        Row row = row(a.kind().id);
        if (row == null || reason == EventLogic.End.STOPPED) return;
        long now = server.overworld().getDayTime(), time = now % 24000L;
        long from = time < MORNING ? now : now - time + 24000L;
        by.forEach((id, n) -> {
            if (n >= row.kills()) d.waiting.computeIfAbsent(id, i -> new ArrayList<>()).add(new Waiting(row.kind(), from));
        });
    }

    /** Игрок заговорил со старостой: отдать всё, чьё утро настало. null — отдавать нечего. */
    @Nullable
    public static Component claim(ServerPlayer p) {
        Data d = Data.get(p.server);
        List<Waiting> list = d.waiting.get(p.getUUID());
        if (list == null) return null;
        long now = p.server.overworld().getDayTime();
        MutableComponent out = null;
        for (Waiting w : List.copyOf(list)) {
            if (w.from() > now) continue;
            list.remove(w);
            d.setDirty();
            Row row = row(w.kind());
            if (row == null) continue;
            Coins.give(p, row.spurs());
            dev.rezus.vivacore.zhiva.ZhivaStory.first(p, EARNED); // веха для квеста
            for (int i = 0; i < row.pages(); i++) {
                ItemStack page = KnowledgePages.page(p);
                if (!page.isEmpty() && !p.getInventory().add(page)) p.drop(page, false);
            }
            Reputation.add(p, row.reputation(), "event " + w.kind());
            VivaCore.LOGGER.info("Viva Core: награда за {} — {}: {} шпор, {} страниц, репутация {}", w.kind(), p.getGameProfile().getName(), row.spurs(), row.pages(), row.reputation());
            Component line = Component.translatable("vivacore.elder.reward." + w.kind(), p.getDisplayName(), row.spurs());
            out = out == null ? line.copy() : out.append("\n\n").append(line);
        }
        if (list.isEmpty()) d.waiting.remove(p.getUUID());
        return out;
    }
}
