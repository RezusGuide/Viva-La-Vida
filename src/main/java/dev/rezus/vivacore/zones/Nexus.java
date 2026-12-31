package dev.rezus.vivacore.zones;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.Factions;
import dev.rezus.vivacore.journal.Journal;
import dev.rezus.vivacore.orion.Early;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.structures.SitePlanner;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Прото-разум Главного Нексуса и победа над заражением (Н5).
 * <p>
 * Прото-разум один: Viva Core сама ставит его в метку {@code vivacore:core} Нексуса, помечает {@link #TAG} и помнит его UUID;
 * других Прото-разумов {@code SporeGuard} в мир не пускает. Его смерть после стадии финала, кто бы его ни убил, — конец
 * заражения: {@code nexusDestroyed}, фронта нет, новых мобов нет, старые вымирают ({@link #fade}). Пропал или погиб раньше
 * срока — встанет снова.
 * <p>
 * Spore Inquisition (проверено 23.12 на копии полной сборки): без метки {@code proto_nai} держит вокруг Прото-разума
 * загруженной землю 400×400 и гоняет по ней fill, а её таймер {@code proto_scamp_raid} сам убивает его примерно через 10
 * часов — это была бы ложная победа; с меткой через 45 минут превращает в другого босса. Поэтому метка стоит, а таймер
 * держим на нуле ({@link #calm}). Номера в «09 Тесты» нет — NexusGameTests, FrontBench.
 */
public final class Nexus {
    private Nexus() {}

    public static final String TAG = "vivacore_nexus";
    private static final String TIMER = "proto_scamp_raid";
    /** Сколько проверок подряд Прото-разума не видно, прежде чем ставить нового. */
    private static final int MISSING = 10;

    static final class Data extends SavedData {
        static final String ID = "vivacore_nexus";
        private static final Factory<Data> FACTORY = new Factory<>(Data::new, Data::load, null);
        @Nullable UUID proto;

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
        }

        private static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            if (tag.hasUUID("proto")) d.proto = tag.getUUID("proto");
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            if (proto != null) tag.putUUID("proto", proto);
            return tag;
        }
    }

    private static int missing;

    public static boolean isOurs(Entity e) {
        return e.getTags().contains(TAG);
    }

    // ---------------------------------------------------------------- Прото-разум на месте

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 == 9 && !(server instanceof GameTestServer)) guard(server);
        if (server.getTickCount() % 100 == 29 && Structures.nexusDestroyed(server)) {
            // планеты больны сами по себе: победа на Земле их не лечит
            for (ServerLevel l : server.getAllLevels()) if (dev.rezus.vivacore.planets.Planets.of(l) == null) fade(l);
        }
        if (server.getTickCount() % 40 == 15 && saved(server)) for (ServerPlayer p : server.getPlayerList().getPlayers()) praise(p);
    }

    /** Земля у ядра загружена — Прото-разум должен стоять там. @return он, если на месте */
    @Nullable
    public static Entity guard(MinecraftServer server) {
        BlockPos core = Structures.cache(server).nexusCore();
        ServerLevel level = server.overworld();
        if (core == null || Structures.nexusDestroyed(server) || !Structures.isPlaced(server, SiteType.NEXUS)
                || !BuiltInRegistries.ENTITY_TYPE.containsKey(Early.PROTO) || !level.isPositionEntityTicking(core)
                || !level.areEntitiesLoaded(ChunkPos.asLong(core))) {
            missing = 0;
            return null;
        }
        Data d = Data.get(server);
        Entity e = d.proto == null ? null : level.getEntity(d.proto);
        if (e != null && e.isAlive()) {
            missing = 0;
            if (e.distanceToSqr(core.getX() + 0.5, core.getY(), core.getZ() + 0.5) > 12 * 12) e.teleportTo(core.getX() + 0.5, core.getY(), core.getZ() + 0.5);
            calm(e);
            return e;
        }
        if (d.proto != null && ++missing < MISSING) return null;
        missing = 0;
        e = place(level, core);
        d.proto = e == null ? null : e.getUUID();
        d.setDirty();
        if (e != null) VivaCore.LOGGER.info("Viva Core: Прото-разум встал у Нексуса, {}", core.toShortString());
        return e;
    }

    @Nullable
    private static Entity place(ServerLevel level, BlockPos core) {
        if (!(BuiltInRegistries.ENTITY_TYPE.get(Early.PROTO).create(level) instanceof Mob m)) return null;
        m.addTag(TAG);
        m.addTag(QUIET);
        m.moveTo(core.getX() + 0.5, core.getY(), core.getZ() + 0.5, 0, 0);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(core), MobSpawnType.EVENT, null);
        var health = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (VivaConfig.nexusHealth() > 0 && health != null) {
            health.setBaseValue(VivaConfig.nexusHealth());
            m.setHealth(m.getMaxHealth());
        }
        m.setPersistenceRequired();
        if (!level.addFreshEntity(m)) return null;
        calm(m);
        return m;
    }

    /** Метка Inquisition: этот Прото-разум её стартовое событие не запускает. */
    public static final String QUIET = "proto_nai";

    /** Таймер Inquisition — на ноль: на нуле он не идёт и ничего не запускает. */
    public static void calm(Entity e) {
        var board = e.getServer().getScoreboard();
        var timer = board.getObjective(TIMER);
        if (timer == null) return;
        var score = board.getOrCreatePlayerScore(e, timer);
        if (score.get() != 0) score.set(0);
    }

    // ---------------------------------------------------------------- защитники

    /** Бой идёт столько тиков после последней раны; защитники ближе GUARD_RANGE, новый не чаще GUARD_PAUSE. */
    private static final int FIGHT = 600, GUARD_RANGE = 48, GUARD_PAUSE = 300;
    private static long woundedAt = Long.MIN_VALUE / 2, guardAt = Long.MIN_VALUE / 2;

    public static void wounded(ServerLevel level) {
        woundedAt = level.getGameTime();
    }

    static void resetFight() {
        woundedAt = guardAt = Long.MIN_VALUE / 2;
    }

    /** Пока Прото-разум бьют, он зовёт защитников без предела (Proto.SummonHelpers): держим 2 + число игроков, по одному. */
    public static boolean crowded(ServerLevel level, Entity e) {
        long now = level.getGameTime();
        if (now - woundedAt > FIGHT || !(e instanceof Mob)) return false;
        UUID id = Data.get(level.getServer()).proto;
        Entity proto = id == null ? null : level.getEntity(id);
        return proto != null && near(proto, e) && crowded(level, proto, now);
    }

    public static boolean near(Entity proto, Entity e) {
        return proto.distanceToSqr(e) < GUARD_RANGE * GUARD_RANGE;
    }

    public static boolean crowded(ServerLevel level, Entity proto, long now) {
        if (now - guardAt < GUARD_PAUSE) return true;
        double r = VivaConfig.bossPlayerRadius();
        long players = level.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(proto) < r * r).count();
        int guards = level.getEntitiesOfClass(Mob.class, proto.getBoundingBox().inflate(GUARD_RANGE), m -> m != proto && m.isAlive() && Factions.isSporeMob(m)).size();
        if (guards >= 2 + players) return true;
        guardAt = now;
        return false;
    }

    // ---------------------------------------------------------------- победа

    /** Сам по себе Прото-разум не умирает: ни от холода, ни от тесноты. Огонь, взрыв и любой, кто бьёт, — работают. */
    public static void onDamage(LivingIncomingDamageEvent event) {
        LivingEntity e = event.getEntity();
        if (isOurs(e) && !wounds(event.getSource()) || event.getSource().getEntity() == null && (event.getSource().is(DamageTypeTags.IS_FREEZING) || airless(event.getSource())) && sheltered(e)) event.setCanceled(true);
    }

    /**
     * В холодном месте внутри фронта заражённые от самого холода не умирают: иначе простой заражённый в снегу гибнет за
     * 10–20 секунд (замер 30.12), и игроки видят, что мобы «исчезают». То же на заражаемой планете: там холодно всегда.
     * Холодное оружие и машины их морозят как прежде.
     */
    private static boolean sheltered(LivingEntity e) {
        if (!(e.level() instanceof ServerLevel level) || !dev.rezus.vivacore.protection.SporeGuard.isSporeType(e.getType())) return false;
        if (dev.rezus.vivacore.planets.Planets.alien(level)) return true;
        return SitePlanner.cold(level.getBiome(e.blockPosition())) && Front.covers(level, e.blockPosition());
    }

    /**
     * На планете любому виду Spore воздух не нужен (просьба Батыра 30.12). Тег Northstar doesnt_require_oxygen — список, и новый вид
     * из него выпал бы, как chemist. Под водой и в лаве дышать по-прежнему нечем. Холод и жара планеты — NorthstarClimateMixin.
     */
    public static void onBreathe(net.neoforged.neoforge.event.entity.living.LivingBreatheEvent event) {
        LivingEntity e = event.getEntity();
        if (!event.canBreathe() && !e.level().isClientSide() && dev.rezus.vivacore.planets.Planets.alien(e.level()) && e.getEyeInFluidType().isAir()
                && dev.rezus.vivacore.protection.SporeGuard.isSporeType(e.getType())) event.setCanBreathe(true);
    }

    private static final net.minecraft.resources.ResourceLocation STARVATION = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("spore", "starvation");

    /** Внутри фронта и на планете заражённые не умирают от голода: Spore морит простых за пять минут без добычи, в холоде — за две с половиной. */
    public static void onEffect(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable event) {
        LivingEntity e = event.getEntity();
        if (VivaConfig.frontStarve() || event.getEffectInstance() == null || !event.getEffectInstance().getEffect().is(STARVATION)) return;
        if (!(e.level() instanceof ServerLevel level) || !Factions.isSporeMob(e)) return;
        if (dev.rezus.vivacore.planets.Planets.alien(level) || Front.covers(level, e.blockPosition())) {
            event.setResult(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Удушье Northstar. Мобам Spore воздух не нужен (тег doesnt_require_oxygen), но отдельные из них всё равно задыхались. */
    private static boolean airless(DamageSource s) {
        return s.typeHolder().unwrapKey().map(k -> k.location().getNamespace().equals("northstar") && k.location().getPath().contains("suffocat")).orElse(false);
    }

    private static boolean wounds(DamageSource s) {
        return s.getEntity() != null || s.getDirectEntity() != null || s.is(DamageTypeTags.IS_EXPLOSION) || s.is(DamageTypeTags.IS_FIRE)
                || s.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    public static void onDeath(LivingDeathEvent event) {
        LivingEntity e = event.getEntity();
        MinecraftServer server = e.getServer();
        if (server == null || !isOurs(e) || Structures.nexusDestroyed(server)) return;
        if (Early.tooEarly(server)) { // команда оператора до срока: победы нет, встанет новый
            Data.get(server).proto = null;
            Data.get(server).setDirty();
            return;
        }
        Entity by = event.getSource().getEntity();
        VivaCore.LOGGER.info("Viva Core: Прото-разум Нексуса убит ({}), заражение кончилось", by == null ? event.getSource().getMsgId() : by.getScoreboardName());
        Structures.setNexusDestroyed(server, true);
        server.getPlayerList().broadcastSystemMessage(Component.translatable(saved(server) ? "vivacore.finale.earth.broadcast"
                : Orion.isProgramCancelled(server) ? "vivacore.finale.earth.almost" : "vivacore.finale.proto.killed"), false);
    }

    /** Старые мобы без Нексуса вымирают: раз в 5 секунд теряют седьмую часть здоровья. */
    public static void fade(ServerLevel level) {
        List<LivingEntity> sick = new ArrayList<>();
        for (Entity e : level.getAllEntities()) if (e instanceof LivingEntity l && Factions.isSporeMob(e) && l.isAlive()) sick.add(l);
        for (LivingEntity e : sick) {
            float part = e.getMaxHealth() / 7 + 1;
            if (e.getHealth() > part) {
                e.setHealth(e.getHealth() - part);
            } else {
                e.kill();
                // в чанке без тиков тело не исчезнет само
                if (e.isAlive() || !level.isPositionEntityTicking(e.blockPosition())) e.discard();
            }
        }
    }

    // ---------------------------------------------------------------- финал Земли

    /** Код принят, Прото-разум убит и оборона после кода позади ({@link dev.rezus.vivacore.events.Defence}). */
    public static boolean saved(MinecraftServer server) {
        return Orion.isProgramCancelled(server) && Structures.nexusDestroyed(server) && dev.rezus.vivacore.events.Defence.over(server);
    }

    /** Запись в Летописи — каждому, кто в сети или войдёт позже. Слова Живы, кота и старосты — у них самих. */
    static void praise(ServerPlayer p) {
        dev.rezus.vivacore.zhiva.ZhivaStory.recheck(p); // раньше, чем откроется запись: иначе её примут за старую
        Journal.Entry entry = Journal.next(p, Journal.FINALE);
        if (entry != null) Journal.open(p, entry);
        if (dev.rezus.vivacore.zhiva.ZhivaStory.earlyFinale(p)) Journal.remind(p, Journal.FINALE);
    }
}
