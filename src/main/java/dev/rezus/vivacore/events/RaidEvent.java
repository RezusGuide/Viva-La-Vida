package dev.rezus.vivacore.events;

import com.mojang.authlib.GameProfile;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.compat.FtbChunksCompat;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.mixin.RaidAccessor;
import dev.rezus.vivacore.mixin.RaidsAccessor;
import dev.rezus.vivacore.village.Village;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.entity.raid.Raids;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Рейд разбойников на базу игрока: настоящий ванильный {@link Raid} у дома. Ваниль считает рейд вне деревни
 * недействительным и сразу его снимает — для рейдов ивента это отключает {@link dev.rezus.vivacore.mixin.RaidMixin}.
 * Волны начинаются, только когда чанк дома загружен (кто-то рядом); если за время ивента никто не пришёл — рейд уходит.
 */
public class RaidEvent extends EventLogic {
    private static final String RAID = "raid", DIMENSION = "dimension", CENTER = "center";
    static final String PLAYER = "player";
    /** Радиус, в котором ваниль относит место к рейду (ServerLevel.getRaidAt). */
    private static final double RAID_RADIUS = Math.sqrt(Raid.VALID_RAID_RADIUS_SQR);
    /** Больше волн таблицы ванили (RaiderType) не знают. */
    private static final int MAX_WAVES = 7;

    /**
     * Куда идут рейд и ракета: база игрока — дом (модуль home) → чанки FTB → кровать, иначе где он сейчас. Деревня фелинов и
     * events.villageMargin блоков вокруг неё — никогда (Батыр 20.12); дома игроков, вошедшие в границу, — не деревня (Р6). null — вне деревни места нет: событие для него пропускают.
     */
    @Nullable
    static GlobalPos target(MinecraftServer server, GameProfile profile) {
        ServerPlayer online = server.getPlayerList().getPlayer(profile.getId());
        return target(server, profile, online);
    }

    @Nullable
    static GlobalPos target(MinecraftServer server, GameProfile profile, @Nullable ServerPlayer online) {
        GlobalPos home = HomeData.get(server).homeOf(profile.getId()).map(HomeData.Home::pos).orElse(null);
        if (home != null && !village(server, home)) return home;
        ChunkPos base = FtbChunksCompat.base(profile.getId(), c -> !village(server, GlobalPos.of(Level.OVERWORLD, c.getMiddleBlockPosition(0))));
        if (base != null) {
            BlockPos mid = base.getMiddleBlockPosition(0);
            server.overworld().getChunk(base.x, base.z); // высота известна только у загруженного чанка
            return GlobalPos.of(Level.OVERWORLD, server.overworld().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, mid));
        }
        if (online == null) return null;
        if (online.getRespawnPosition() != null) {
            GlobalPos bed = GlobalPos.of(online.getRespawnDimension(), online.getRespawnPosition());
            if (!village(server, bed)) return bed;
        }
        GlobalPos here = GlobalPos.of(online.level().dimension(), online.blockPosition());
        return village(server, here) ? null : here;
    }

    static boolean village(MinecraftServer server, GlobalPos at) {
        return Village.near(server, at, VivaConfig.eventVillageMargin(), false);
    }

    static EventManager.Started start(MinecraftServer server, String playerName, GlobalPos target, int level, int ticks) {
        return startRaid(server, EventKind.RAID, playerName, target, level, ticks);
    }

    /** Ванильный рейд у дома для ивента вида kind: набег или мародёры ({@link MarauderEvent}). */
    static EventManager.Started startRaid(MinecraftServer server, EventKind kind, String playerName, GlobalPos target, int level, int ticks) {
        ServerLevel world = server.getLevel(target.dimension());
        if (world == null || !world.dimensionType().hasRaids()) return fail("vivacore.event.raid.error.dimension");
        if (village(server, target)) return fail("vivacore.event.error.village");
        if (world.getDifficulty() == Difficulty.PEACEFUL) return fail("vivacore.event.error.peaceful");
        if (world.getGameRules().getBoolean(GameRules.RULE_DISABLE_RAIDS)) return fail("vivacore.event.raid.error.gamerule");
        if (world.getRaidAt(target.pos()) != null) return fail("vivacore.event.raid.error.nearby");

        Raids raids = world.getRaids();
        int id = ((RaidsAccessor) raids).vivacore$uniqueId();
        CompoundTag data = new CompoundTag();
        data.putInt(RAID, id);
        data.putString(DIMENSION, target.dimension().location().toString());
        data.put(CENTER, NbtUtils.writeBlockPos(target.pos()));
        data.putString(PLAYER, playerName);
        Component error = EventManager.conflict(server, kind, data);
        if (error != null) return EventManager.Started.fail(error);

        Raid raid = new Raid(id, world, target.pos());
        raid.setRaidOmenLevel(level);
        ((RaidAccessor) raid).vivacore$setNumGroups(Math.min(MAX_WAVES, VivaConfig.raidBaseWaves() + level));
        ((RaidsAccessor) raids).vivacore$raidMap().put(id, raid);
        raids.setDirty();
        return EventManager.start(server, kind, ticks, data);
    }

    private static EventManager.Started fail(String key) {
        return EventManager.Started.fail(Component.translatable(key));
    }

    @Nullable
    static ServerLevel level(MinecraftServer server, ActiveEvent e) {
        ResourceLocation id = ResourceLocation.tryParse(e.data().getString(DIMENSION));
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    @Nullable
    static Raid raid(MinecraftServer server, ActiveEvent e) {
        ServerLevel level = level(server, e);
        return level == null ? null : level.getRaids().get(e.data().getInt(RAID));
    }

    @Override
    @Nullable
    GlobalPos where(ActiveEvent e) {
        ResourceLocation id = ResourceLocation.tryParse(e.data().getString(DIMENSION));
        return id == null ? null : GlobalPos.of(ResourceKey.create(Registries.DIMENSION, id), center(e));
    }

    static BlockPos center(ActiveEvent e) {
        return NbtUtils.readBlockPos(e.data(), CENTER).orElse(BlockPos.ZERO);
    }

    /** Место pos — «деревня» для этого рейда, хотя жителей нет: рейд ивента и недалеко от его центра. */
    public static boolean countsAsVillage(Raid raid, BlockPos pos) {
        if (!(raid.getLevel() instanceof ServerLevel level) || raid.getCenter().distSqr(pos) > Raid.VALID_RAID_RADIUS_SQR) return false;
        String dimension = level.dimension().location().toString();
        for (ActiveEvent e : EventData.get(level.getServer()).events()) {
            if (e.kind().logic instanceof RaidEvent && e.data().getInt(RAID) == raid.getId() && e.data().getString(DIMENSION).equals(dimension)) return true;
        }
        return false;
    }

    /** Данные ивента: рейд идёт и без игроков (GameTest). */
    static final String ALONE = "alone";
    /**
     * Игрок «у дома»: волна появляется до 64 блоков от центра, и с этого расстояния весь круг у игрока загружен (дальность 8 чанков).
     * Столько тиков после его прихода ждём, пока поднимутся вышедшие раньше разбойники.
     */
    private static final double AROUND = 64;
    private static final int LOADING = 200;
    /** Номер ивента → когда у дома появился игрок. Перезапуск начинает ожидание заново — это и нужно. */
    private static final java.util.Map<Integer, Long> SINCE = new java.util.HashMap<>();

    /**
     * Рейд ивента стоит, пока у дома никого нет, и ещё 10 секунд после прихода. Ваниль считает волну отбитой, когда не видит живых
     * разбойников, а после перезапуска или в базе с принудительной загрузкой чанков их чанки ещё не поднялись: выходила победа без боя.
     */
    public static boolean waits(Raid raid) {
        if (!(raid.getLevel() instanceof ServerLevel level)) return false;
        ActiveEvent mine = null;
        for (ActiveEvent e : EventData.get(level.getServer()).events()) {
            if (e.kind().logic instanceof RaidEvent && e.data().getInt(RAID) == raid.getId()
                    && e.data().getString(DIMENSION).equals(level.dimension().location().toString())) mine = e;
        }
        if (mine == null || mine.data().getBoolean(ALONE)) return false;
        net.minecraft.world.phys.Vec3 home = net.minecraft.world.phys.Vec3.atCenterOf(raid.getCenter());
        boolean near = false;
        for (ServerPlayer p : level.players()) {
            near |= p.isAlive() && !p.isSpectator() && !dev.rezus.vivacore.builder.Builder.is(p) && p.position().distanceToSqr(home) < AROUND * AROUND;
        }
        if (!near) {
            SINCE.remove(mine.id());
            return true;
        }
        long now = level.getGameTime();
        return now - SINCE.computeIfAbsent(mine.id(), i -> now) < LOADING && raid.getGroupsSpawned() > 0;
    }

    static void onServerStopped() {
        SINCE.clear();
    }

    /** Два рейда сразу — можно, если их круги не пересекаются. */
    @Nullable
    @Override
    Component sameKindConflict(ActiveEvent other, CompoundTag data) {
        if (!other.data().getString(DIMENSION).equals(data.getString(DIMENSION))) return null;
        BlockPos a = NbtUtils.readBlockPos(other.data(), CENTER).orElse(BlockPos.ZERO);
        BlockPos b = NbtUtils.readBlockPos(data, CENTER).orElse(BlockPos.ZERO);
        return a.distSqr(b) < 4 * RAID_RADIUS * RAID_RADIUS ? Component.translatable("vivacore.event.raid.error.nearby") : null;
    }

    @Override
    void tick(MinecraftServer server, ActiveEvent e) {
        Raid raid = raid(server, e);
        if (raid == null || raid.isStopped() || raid.isLoss()) EventManager.end(server, e, End.FAILED);
        else if (raid.isVictory()) EventManager.end(server, e, End.WON);
        else if (server.getTickCount() % 40 == 0) for (Raider r : raid.getAllRaiders()) march(r, center(e));
    }

    /** Игрока в стольких блоках разбойник замечает и сквозь деревья; ближе стольких к дому — уже пришёл. */
    private static final double NOTICE = 24, ARRIVED = 12;

    /**
     * Ведёт к дому: ваниль ходит к центру рейда случайными шажками и ищет деревенские точки, а у базы игрока их нет —
     * за четыре минуты разбойники не проходили и полпути (docs/event-bench.md).
     */
    static void march(Raider r, BlockPos center) {
        if (!r.isAlive() || r.isPassenger() || r.getTarget() != null && r.getTarget().isAlive()) return;
        if (r.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.isRunning() && g.getGoal() instanceof MarauderLootGoal)) return; // роется в сундуке
        net.minecraft.world.entity.player.Player p = r.level().getNearestPlayer(r.getX(), r.getY(), r.getZ(), NOTICE,
                x -> x instanceof ServerPlayer s && s.isAlive() && !dev.rezus.vivacore.builder.Builder.untouchable(s));
        if (p != null) r.setTarget(p);
        else if (r.blockPosition().distSqr(center) > ARRIVED * ARRIVED && r.getNavigation().isDone()) step(r, center);
    }

    /**
     * Переход длиной STEP в сторону дома, по поверхности. Целиком дорогу ваниль ищет только в пределах чутья моба (32 блока): дальше она
     * отдаёт обрубок, и разбойники вставали в 50–100 блоках от базы. Прямо не пройти — забираем вбок.
     */
    private static void step(Raider r, BlockPos center) {
        double dx = center.getX() + 0.5 - r.getX(), dz = center.getZ() + 0.5 - r.getZ(), d = Math.sqrt(dx * dx + dz * dz), a = Math.atan2(dz, dx);
        if (d < 1) return;
        double len = Math.min(d, STEP);
        for (int turn : TURNS) {
            double b = a + Math.toRadians(turn);
            BlockPos to = BlockPos.containing(r.getX() + Math.cos(b) * len, 0, r.getZ() + Math.sin(b) * len);
            if (!r.level().hasChunkAt(to)) continue;
            to = len == d ? center : r.level().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, to);
            net.minecraft.world.level.pathfinder.Path path = r.getNavigation().createPath(to, 1);
            if (path == null || path.getEndNode() == null) continue;
            BlockPos end = path.getEndNode().asBlockPos();
            if (!path.canReach() && end.distSqr(r.blockPosition()) < 36) continue; // обрубок под ногами
            r.getNavigation().moveTo(path, 1.05);
            return;
        }
    }

    private static final double STEP = 20;
    private static final int[] TURNS = {0, 40, -40, 80, -80, 130, -130};

    @Override
    void onEnd(MinecraftServer server, ActiveEvent e, End reason) {
        SINCE.remove(e.id());
        if (reason == End.WON) return; // ваниль сама показывает победу и снимает рейд
        Raid raid = raid(server, e);
        ServerLevel level = level(server, e);
        if (raid == null || level == null) return;
        for (Raider r : List.copyOf(raid.getAllRaiders())) ZombieEvent.vanish(level, r);
        raid.stop();
    }

    @Override
    public Component title(ActiveEvent e) {
        return Component.translatable("vivacore.event.raid", e.data().getString(PLAYER));
    }

    @Override
    Component startMessage(ActiveEvent e) {
        BlockPos c = NbtUtils.readBlockPos(e.data(), CENTER).orElse(BlockPos.ZERO);
        return Component.translatable("vivacore.event.raid.start", e.data().getString(PLAYER), c.getX(), c.getZ());
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        return Component.translatable(reason == End.WON ? "vivacore.event.raid.end.won" : "vivacore.event.raid.end.left", e.data().getString(PLAYER));
    }
}
