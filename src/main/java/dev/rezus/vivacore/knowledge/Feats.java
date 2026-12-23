package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.compat.ChromewareCompat;
import dev.rezus.vivacore.compat.DragonCompat;
import dev.rezus.vivacore.events.ActiveEvent;
import dev.rezus.vivacore.events.EventKind;
import dev.rezus.vivacore.events.EventManager;
import dev.rezus.vivacore.journal.Journal;
import dev.rezus.vivacore.orders.OrdersRegistry;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Подвиги (часть Б, docs/knowledge/part-b.md, раздел 3): общая система для простых. Каждый тик ничего не меряется: смерть
 * моба и конец ивента — по событию, остальное — сверка раз в {@code knowledge.featCheckSeconds}, биом и импланты — раз в
 * {@code knowledge.featSlowSeconds}. Подвиг ничего не запирает и в испытание не идёт. Сделанное до открытия стадии не
 * пропадает: подвиг приходит вместе с ней. Номера в «09 Тесты» нет — {@code PartBGameTests}.
 */
public final class Feats {
    private Feats() {}

    /** Кто ранил моба: в данных самого моба, чтобы пережить перезапуск посреди боя с боссом. */
    private static final String HURT_BY = "vivacore_feat_hurt_by";

    /** GameTest: игроки тестов не в списке сервера. */
    static final java.util.Map<UUID, ServerPlayer> OFF_LIST = new java.util.HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(Feats::onDamage);
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, Feats::onDeath); // последним: смерть могли отменить
        MachineFeats.register(bus);
    }

    private static List<Knowledge> feats(MinecraftServer server) {
        return KnowledgeManager.index(server).feats();
    }

    private static FeatProgress progress(ServerPlayer p) {
        return p.getData(VivaRegistries.FEAT_PROGRESS);
    }

    // --- счёт ---

    /** Сколько игрок сделал, в единицах {@code goal}. */
    static double value(ServerPlayer p, Knowledge k) {
        Feat f = k.feat();
        if (f.shared()) return FeatData.get(p.server).count(k.id());
        return switch (f.type()) {
            // ключ — тот же объект, что в реестре: StatType сравнивает по ссылке
            case STAT -> p.getStats().getValue(Stats.CUSTOM.get(java.util.Objects.requireNonNull(BuiltInRegistries.CUSTOM_STAT.get(f.stat()))));
            case ORDERS -> p.getData(OrdersRegistry.PROGRESS).total();
            case JOURNAL -> {
                Set<String> have = Journal.opened(p);
                yield f.ids().stream().filter(have::contains).count();
            }
            default -> f.mode() == Feat.Mode.SET ? progress(p).set(k.id()).size() : progress(p).number(k.id());
        };
    }

    static boolean done(ServerPlayer p, Knowledge k) {
        return value(p, k) >= k.feat().goal() && (!k.feat().shared() || FeatData.get(p.server).took(k.id(), p.getUUID()));
    }

    /** Раз в секунду у игрока: сверить дешёвое и выдать сделанное. */
    static void tick(ServerPlayer p, int t) {
        if (t % (VivaConfig.knowledgeFeatCheckSeconds() * 20) != 0) return;
        check(p, t % (VivaConfig.knowledgeFeatSlowSeconds() * 20) == 0);
    }

    /** @param slow проверить и то, что стоит дороже: биом и импланты */
    static void check(ServerPlayer p, boolean slow) {
        MachineFeats.Sample machines = new MachineFeats.Sample();
        for (Knowledge k : feats(p.server)) {
            if (KnowledgeManager.knows(p.getUUID(), k)) continue;
            sample(p, k, slow);
            machines.take(p, k, VivaConfig.knowledgeFeatCheckSeconds());
            if (done(p, k)) Learning.learn(p, k); // стадия закрыта — придёт, когда откроется
        }
    }

    private static void sample(ServerPlayer p, Knowledge k, boolean slow) {
        Feat f = k.feat();
        switch (f.type()) {
            case DIMENSION -> visit(p, k, p.level().dimension().location());
            case BIOME -> {
                if (slow) p.level().getBiome(p.blockPosition()).unwrapKey().ifPresent(b -> visit(p, k, b.location()));
            }
            case IMPLANTS -> {
                if (slow) progress(p).best(k.id(), ChromewareCompat.implantCount(p));
            }
            case RIDE -> {
                Entity e = p.getVehicle();
                if (e == null || !f.wants(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()))) return;
                if (!f.flag("owned") || e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID())) progress(p).best(k.id(), 1);
            }
            default -> { }
        }
    }

    private static void visit(ServerPlayer p, Knowledge k, ResourceLocation where) {
        if (k.feat().ids().contains(where.toString())) count(p, k, where.toString());
    }

    /** Засчитать один раз: в набор или в число. */
    private static void count(ServerPlayer p, Knowledge k, String what) {
        switch (k.feat().mode()) {
            case SET -> progress(p).mark(k.id(), what);
            case SUM -> progress(p).add(k.id(), 1);
            case BEST, ONCE -> progress(p).best(k.id(), 1);
        }
    }

    // --- бой ---

    /** Игрок за ударом: сам, хозяин питомца. Машины (FakePlayer) — никто. */
    @Nullable
    public static ServerPlayer player(DamageSource source) {
        Entity by = source.getEntity();
        if (by instanceof OwnableEntity pet && pet.getOwner() != null) by = pet.getOwner();
        return by instanceof ServerPlayer p && !(p instanceof FakePlayer) ? p : null;
    }

    /** Враг: монстр или машина армии. */
    static boolean enemy(LivingEntity e) {
        return e instanceof net.minecraft.world.entity.monster.Enemy || e instanceof dev.rezus.vivacore.army.OrionMachine;
    }

    private static boolean wanted(MinecraftServer server, LivingEntity e) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        for (Knowledge k : feats(server)) if (k.feat().type() == Feat.Type.KILL && k.feat().wants(id)) return true;
        return false;
    }

    private static void onDamage(LivingDamageEvent.Post e) {
        LivingEntity hurt = e.getEntity();
        if (hurt instanceof Player || hurt.getServer() == null || !VivaConfig.knowledgeEnabled()) return;
        ServerPlayer p = player(e.getSource());
        if (p == null || !wanted(p.server, hurt)) return;
        CompoundTag data = hurt.getPersistentData(), by = data.getCompound(HURT_BY);
        by.putBoolean(p.getStringUUID(), true);
        data.put(HURT_BY, by);
    }

    private static void onDeath(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        MinecraftServer server = dead.getServer();
        if (dead instanceof Player || server == null || !VivaConfig.knowledgeEnabled() || !wanted(server, dead)) return;
        Set<UUID> who = new HashSet<>();
        for (String id : dead.getPersistentData().getCompound(HURT_BY).getAllKeys()) who.add(UUID.fromString(id));
        ServerPlayer last = player(e.getSource());
        if (last == null && dead.getKillCredit() instanceof ServerPlayer p && !(p instanceof FakePlayer)) last = p;
        if (last != null) who.add(last.getUUID());
        who.removeIf(id -> dev.rezus.vivacore.builder.Builder.is(server, id));
        killed(server, dead, who);
    }

    static void killed(MinecraftServer server, LivingEntity dead, Set<UUID> who) {
        if (who.isEmpty()) return;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType());
        for (Knowledge k : feats(server)) {
            Feat f = k.feat();
            if (f.type() != Feat.Type.KILL || !f.wants(id)) continue;
            if (f.flag("wild") && dead instanceof OwnableEntity o && o.getOwnerUUID() != null) continue;
            int age = (int) f.number("min_dragon_stage", 0);
            if (age > 0 && DragonCompat.stage(dead) < age) continue;
            if (!f.event().isEmpty() && !running(server, f.event())) continue;
            if (f.shared()) FeatData.get(server).add(k.id(), who);
            for (UUID u : who) {
                ServerPlayer p = server.getPlayerList().getPlayer(u);
                if (p == null) p = OFF_LIST.get(u);
                if (p == null || KnowledgeManager.knows(u, k)) continue;
                if (!f.shared()) count(p, k, id.toString());
                if (done(p, k)) Learning.learn(p, k);
            }
        }
    }

    private static boolean running(MinecraftServer server, String event) {
        EventKind kind = EventKind.byId(event);
        return kind != null && EventManager.isActive(server, kind);
    }

    // --- ивенты ---

    /** Ивент закончился победой (зовёт {@code EventManager.end}). place — где он шёл, null — везде. */
    public static void eventWon(MinecraftServer server, ActiveEvent e, @Nullable GlobalPos place) {
        if (!VivaConfig.knowledgeEnabled()) return;
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) eventWon(p, e.kind(), place);
    }

    static void eventWon(ServerPlayer p, EventKind kind, @Nullable GlobalPos place) {
        if (p.isSpectator() || dev.rezus.vivacore.builder.Builder.is(p)) return;
        double near = VivaConfig.knowledgeFeatNearRadius();
        for (Knowledge k : feats(p.server)) {
            Feat f = k.feat();
            if (f.type() != Feat.Type.EVENT || !f.event().equals(kind.id) || KnowledgeManager.knows(p.getUUID(), k)) continue;
            if (f.credit() == Feat.Credit.NEAR && place != null && (p.level().dimension() != place.dimension()
                    || p.blockPosition().distSqr(place.pos()) > near * near)) continue;
            count(p, k, f.event());
            if (done(p, k)) Learning.learn(p, k);
        }
    }
}
