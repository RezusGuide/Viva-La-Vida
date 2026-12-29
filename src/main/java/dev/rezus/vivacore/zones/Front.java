package dev.rezus.vivacore.zones;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.Factions;
import dev.rezus.vivacore.builder.Builder;
import dev.rezus.vivacore.protection.SiteProtection;
import dev.rezus.vivacore.protection.SporeGuard;
import dev.rezus.vivacore.shield.Shields;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.Structures;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Фронт заражения (Н2). Источник один — Нексус.
 * <p>
 * До стадии protection.sporeOpenStage мобы Spore живут только ближе zones.front.restRadius от Нексуса, ничего не растёт. С неё
 * фронт — круг от Нексуса — растёт на perDay блоков за игровой день (по тикам, пока кто-то в сети). Внутри — мобы (доля в
 * {@link InfluenceZones}), очаги (курганы Spore) у игроков и, ближе к финалу, орды. Очаг, уничтоженный не самим заражением,
 * отодвигает фронт. Ближе spawnSafe от спавна, в деревне, постройках и под щитами блоки не заражаются и ничего не растёт
 * никогда ({@link #infects}); мобы у спавна бывают редко.
 * <p>
 * Цена: проверка фронта — одна дистанция; пересчёт — раз в секунду; число мобов — раз в 5 секунд. Номера в «09 Тесты» нет —
 * FrontGameTests.
 */
public final class Front {
    private Front() {}

    /** Мобы, поставленные фронтом: далеко от игроков убираются, как обычные (Spore Inquisition делает заражённых вечными). */
    public static final String TAG = "vivacore_front", DWELLER = "vivacore_dweller";
    /** Очаг фронта: его уничтожение отодвигает фронт. */
    public static final String HEARTH = "vivacore_hearth";
    private static final double DAY = 24000;

    public static final class Data extends SavedData {
        static final String ID = "vivacore_front";
        private static final Factory<Data> FACTORY = new Factory<>(Data::new, Data::load, null);
        boolean started;
        double radius;
        /** Время мира (gameTime), раньше которого новой орды нет. */
        long nextHorde;

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
        }

        private static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            d.started = tag.getBoolean("started");
            d.radius = tag.getDouble("radius");
            d.nextHorde = tag.getLong("nextHorde");
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putBoolean("started", started);
            tag.putDouble("radius", radius);
            tag.putLong("nextHorde", nextHorde);
            return tag;
        }
    }

    // ---------------------------------------------------------------- где заражение

    /** Радиус фронта сейчас; 0 — фронта нет (рано, нет Нексуса или он уничтожен). */
    public static double radius(MinecraftServer server) {
        var c = Structures.cache(server);
        if (c.nexusCore() == null || c.nexusDestroyed() || SporeGuard.locked(server)) return 0;
        Data d = Data.get(server);
        return d.started ? d.radius : VivaConfig.frontStart();
    }

    /** До Нексуса по горизонтали; бесконечность — Нексуса нет или он уничтожен. */
    public static double distance(MinecraftServer server, double x, double z) {
        var c = Structures.cache(server);
        if (c.nexusCore() == null || c.nexusDestroyed()) return Double.POSITIVE_INFINITY;
        return Math.sqrt(Mth.square(c.nexusCore().getX() + 0.5 - x) + Mth.square(c.nexusCore().getZ() + 0.5 - z));
    }

    /** Мобы Spore могут тут жить: до открытия — только у самого Нексуса, потом — внутри фронта. */
    public static boolean covers(Level level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        if (server == null || level.dimension() != Level.OVERWORLD) return false;
        double reach = SporeGuard.locked(server) ? VivaConfig.frontRest() : radius(server);
        return distance(server, pos.getX() + 0.5, pos.getZ() + 0.5) <= reach;
    }

    /** Ближе spawnSafe от спавна мира. */
    public static boolean nearSpawn(ServerLevel level, BlockPos pos) {
        return level.getSharedSpawnPos().atY(0).distSqr(pos.atY(0)) < Mth.square(VivaConfig.frontSpawnSafe());
    }

    /** Блоки тут могут заражаться, а курганы — вставать. */
    public static boolean infects(Level level, BlockPos pos) {
        return level instanceof ServerLevel l && !SporeGuard.locked(l.getServer()) && covers(l, pos) && !nearSpawn(l, pos)
                && !SiteProtection.isProtected(l, pos) && !Shields.covers(l, pos);
    }

    /** Доля заражённых среди враждебных мобов: дальше spawnSafe от спавна — не меньше farShare. Очагов это не касается. */
    public static double mobShare(double distance, double radius, boolean nearSpawn) {
        double s = share(distance, radius, nearSpawn);
        return s <= 0 || nearSpawn ? s : Math.max(s, VivaConfig.frontFarShare());
    }

    /** Доля заражения на расстоянии distance от Нексуса. Чистая функция. */
    public static double share(double distance, double radius, boolean nearSpawn) {
        if (distance > radius) return 0;
        if (nearSpawn) return VivaConfig.frontSpawnShare();
        if (distance < VivaConfig.zonesCoreRadius()) return 1;
        return Math.max(VivaConfig.frontEdgeShare(), 1 - VivaConfig.zonesDropPer1000() * distance / 1000);
    }

    /** Растущее: курганы и всё, что стоит на месте и само разносит заражение. */
    public static boolean grows(EntityType<?> type) {
        return VivaConfig.frontGrowth().contains(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
    }

    // ---------------------------------------------------------------- ход фронта

    private static volatile int mobs;
    /** Кто был внутри фронта секунду назад. */
    private static final Map<UUID, Boolean> INSIDE = new HashMap<>();

    public static void reset() {
        INSIDE.clear();
        mobs = 0;
        Dwellers.reset();
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 3 || server instanceof GameTestServer) return;
        if (server.getTickCount() % 100 == 3) sweep(server.overworld());
        if (radius(server) <= 0) {
            INSIDE.clear();
            return;
        }
        List<ServerPlayer> players = players(server);
        advance(server, 20, !server.getPlayerList().getPlayers().isEmpty());
        for (ServerPlayer p : players) border(p);
        Dwellers.tick(server, players);
        ServerLevel level = server.overworld();
        if (server.getTickCount() % (VivaConfig.frontHearthSeconds() * 20) < 20) for (ServerPlayer p : players) hearthNear(p, level.random);
        if (hordesOpen(server)) hordes(server, players);
    }

    private static List<ServerPlayer> players(MinecraftServer server) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isAlive() && p.level().dimension() == Level.OVERWORLD && !Builder.untouchable(p)) out.add(p);
        }
        return out;
    }

    /** Время прошло: фронт начался или вырос. Никого в сети — стоит. */
    public static void advance(MinecraftServer server, int ticks, boolean online) {
        if (!online || radius(server) <= 0) return;
        Data d = Data.get(server);
        if (!d.started) {
            d.started = true;
            d.radius = VivaConfig.frontStart();
            server.getPlayerList().broadcastSystemMessage(Component.translatable("vivacore.front.start"), false);
        } else {
            d.radius = Math.min(VivaConfig.frontMax(), d.radius + VivaConfig.frontPerDay() * ticks / DAY);
        }
        d.setDirty();
    }

    /** Оператор и тесты: задать радиус. */
    public static void set(MinecraftServer server, double radius) {
        Data d = Data.get(server);
        d.started = radius > 0;
        d.radius = Math.max(0, radius);
        d.setDirty();
    }

    private static void border(ServerPlayer p) {
        boolean in = covers(p.level(), p.blockPosition());
        Boolean was = INSIDE.put(p.getUUID(), in);
        if (was != null && was != in) p.displayClientMessage(Component.translatable(in ? "vivacore.front.enter" : "vivacore.front.leave"), true);
    }

    // ---------------------------------------------------------------- мобы

    /** Есть ли место ещё для одного моба заражения. */
    static boolean room(MinecraftServer server) {
        return mobs < VivaConfig.frontMobsPerPlayer() * Math.max(1, server.getPlayerCount());
    }

    static void counted() {
        mobs++;
    }

    /** Поставленный моб — обитатель постройки: в общий предел не идёт. */
    static void dweller(Mob m) {
        m.addTag(DWELLER);
        mobs--;
    }

    /**
     * Пересчёт мобов; поставленные фронтом и далёкие от всех игроков исчезают, как обычные мобы. Далёкие, но вечные (их такими
     * делает Spore Inquisition) в предел не идут: на копии живого мира 29 загруженных заражённых вдали от постройки занимали
     * весь предел, и рядом с игроком за минуту не встал никто (30.12).
     */
    private static void sweep(ServerLevel level) {
        List<Entity> far = new ArrayList<>();
        mobs = count(level, Factions::isSporeMob, far);
        far.forEach(Entity::discard);
    }

    /** Сколько мобов рядом с игроками; в far — далёкие, которых пора убрать. */
    static int count(ServerLevel level, java.util.function.Predicate<Entity> infected, List<Entity> far) {
        int n = 0;
        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof Mob) || !infected.test(e)) continue;
            if (near(level, e)) n += e.getTags().contains(DWELLER) ? 0 : 1; // у обитателей построек свой предел
            else if (e.getTags().contains(TAG) && !e.hasCustomName()) far.add(e);
        }
        return n;
    }

    /** Ближе 128 блоков к игроку. Не getNearestPlayer: тот не видит наблюдателей, а их мобы иначе исчезали бы на глазах. */
    static boolean near(ServerLevel level, Entity e) {
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(e) < 128 * 128) return true;
        return false;
    }

    /** Моб Spore из строк «до расстояния=тип|тип» в точке. null — Spore нет, список кривой или не влез. */
    @Nullable
    static Mob spawn(ServerLevel level, String id, BlockPos pos, MobSpawnType reason) {
        EntityType<?> type = EntityType.byString(id.trim()).orElse(null);
        if (type == null) return null;
        AABB box = type.getDimensions().makeBoundingBox(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (!level.noCollision(box) || level.containsAnyLiquid(box) || !(type.create(level) instanceof Mob m)) return null;
        m.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), reason, null);
        m.addTag(TAG);
        if (!level.addFreshEntity(m)) return null;
        counted();
        return m;
    }

    // ---------------------------------------------------------------- очаги

    /** Попробовать поставить очаг недалеко от игрока: шанс — доля заражения в этом месте. */
    private static void hearthNear(ServerPlayer p, RandomSource random) {
        ServerLevel level = p.serverLevel();
        double d = distance(p.server, p.getX(), p.getZ());
        if (random.nextDouble() >= share(d, radius(p.server), nearSpawn(level, p.blockPosition()))) return;
        BlockPos at = around(level, p.blockPosition(), VivaConfig.frontHearthMin(), VivaConfig.frontHearthMax(), random);
        if (at != null) hearth(level, at);
    }

    /** Очаг в точке: курган Spore, у Нексуса вырастает больше. null — тут нельзя, тесно или Spore нет. */
    @Nullable
    public static Mob hearth(ServerLevel level, BlockPos at) {
        if (!infects(level, at)) return null;
        EntityType<?> type = EntityType.byString("spore:mound").orElse(null);
        if (type == null || level.getEntities((Entity) null, new AABB(at).inflate(VivaConfig.frontHearthMax()),
                e -> e.getType() == type).size() >= VivaConfig.frontHearthsNear()) return null;
        if (!(type.create(level) instanceof Mob m)) return null;
        m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        double near = 1 - distance(level.getServer(), at.getX(), at.getZ()) / Math.max(1, radius(level.getServer()));
        CompoundTag tag = m.saveWithoutId(new CompoundTag());
        tag.putInt("max_age", 1 + Mth.clamp((int) (near * 4), 0, 3));
        m.load(tag);
        m.setPersistenceRequired();
        m.addTag(HEARTH);
        return level.addFreshEntity(m) ? m : null;
    }

    /** Поверхность на расстоянии min…max в загруженном чанке, не вода. */
    @Nullable
    private static BlockPos around(ServerLevel level, BlockPos center, int min, int max, RandomSource random) {
        for (int i = 0; i < 8; i++) {
            double a = random.nextDouble() * Mth.TWO_PI, r = min + random.nextDouble() * Math.max(0, max - min);
            int x = center.getX() + (int) Math.round(Math.cos(a) * r), z = center.getZ() + (int) Math.round(Math.sin(a) * r);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (level.getFluidState(pos.below()).isEmpty()) return pos;
        }
        return null;
    }

    /** Очаг уничтожен игроком, машиной или кем угодно, кроме самого заражения, — фронт отходит. */
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity e = event.getEntity();
        Entity by = event.getSource().getEntity();
        if (!(e.level() instanceof ServerLevel level) || !e.getTags().contains(HEARTH) || by == null || Factions.isSporeMob(by)) return;
        double was = radius(level.getServer());
        if (was <= 0) return;
        double now = Math.max(Math.min(was, VivaConfig.frontStart()), was - VivaConfig.frontHearthPush());
        set(level.getServer(), now);
        VivaCore.LOGGER.info("Viva Core: очаг у {} уничтожен, фронт {} → {}", e.blockPosition().toShortString(), (int) was, (int) now);
        Component text = Component.translatable(was - now >= 1 ? "vivacore.front.hearth" : "vivacore.front.hearth.last", (int) (was - now));
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(e) < 96 * 96) p.displayClientMessage(text, true);
    }

    // ---------------------------------------------------------------- орды

    /** Орды — ближе к финалу: со стадии hordeStage или когда программа ОРИОНа уже отменена. */
    static boolean hordesOpen(MinecraftServer server) {
        return ServerStage.get(server) >= VivaConfig.frontHordeStage() || dev.rezus.vivacore.orion.Orion.isProgramCancelled(server);
    }

    private static void hordes(MinecraftServer server, List<ServerPlayer> players) {
        Data d = Data.get(server);
        long now = server.overworld().getGameTime();
        if (now < d.nextHorde) return;
        List<ServerPlayer> inside = players.stream().filter(p -> infects(p.level(), p.blockPosition())).toList();
        if (inside.isEmpty()) return;
        long every = VivaConfig.frontHordeMinutes() * 1200L;
        boolean first = d.nextHorde == 0; // первая — не сразу, а через полный срок
        d.nextHorde = now + every;
        d.setDirty();
        if (!first) horde(inside.get(server.overworld().random.nextInt(inside.size())));
    }

    /** Орда у игрока. @return сколько появилось */
    public static int horde(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        List<? extends String> pool = VivaConfig.frontHordeMobs();
        int n = 0;
        // место может оказаться тесным (лес, вода, щит) — до пяти мест, пока орда не соберётся
        for (int spot = 0; spot < 5 && n < VivaConfig.frontHordeCount() && !pool.isEmpty(); spot++) {
            BlockPos at = around(level, p.blockPosition(), 32, 56, level.random);
            if (at != null && !Shields.covers(level, at)) n += pack(p, at, pool, VivaConfig.frontHordeCount() - n);
        }
        if (n > 0) for (ServerPlayer o : level.players()) if (o.distanceToSqr(p) < 96 * 96) o.displayClientMessage(Component.translatable("vivacore.front.horde"), true);
        return n;
    }

    private static int pack(ServerPlayer p, BlockPos at, List<? extends String> pool, int count) {
        ServerLevel level = p.serverLevel();
        int n = 0;
        for (int i = 0; i < count; i++) {
            BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    at.offset(level.random.nextInt(11) - 5, 0, level.random.nextInt(11) - 5));
            Mob m = spawn(level, pool.get(level.random.nextInt(pool.size())), pos, MobSpawnType.EVENT);
            if (m == null) continue;
            m.setTarget(p);
            n++;
        }
        return n;
    }

    // ---------------------------------------------------------------- оператору

    public static Component status(MinecraftServer server) {
        BlockPos spawn = server.overworld().getSharedSpawnPos();
        double toSpawn = distance(server, spawn.getX(), spawn.getZ()), r = radius(server);
        return Component.translatable("vivacore.front.status", (int) r, toSpawn == Double.POSITIVE_INFINITY ? "—" : String.valueOf((int) toSpawn), mobs,
                Structures.nexusDestroyed(server) ? "+" : "—");
    }
}
