package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.structures.SitePlanner;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Охота на босса: он ждёт в случайной точке 1500–3000 блоков от спавна, на охоту — N дней, потом он уходит.
 * Место объявляется сразу, а сам босс ставится, когда рядом с точкой впервые оказался игрок (чанк тикает) — так запуск
 * ивента не заставляет сервер создавать далёкие чанки. Босс помечен номером ивента ({@link #TAG}): если ивент кончился,
 * пока чанк был выгружен, босс исчезает при его загрузке.
 */
public final class BossHuntEvent extends EventLogic {
    /** Как сообщать место: координаты или сторона света и примерное расстояние. */
    public enum Announce { COORDS, DIRECTION }

    public static final String TAG = "vivacore:event_boss";
    static final String TYPE = "type", X = "x", Z = "z", Y = "y", BOSS = "boss", KILLER = "killer";
    private static final ResourceLocation HEALTH = ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "event_boss_health");
    private static final String[] SIDES = {"e", "se", "s", "sw", "w", "nw", "n", "ne"};

    // ---------------------------------------------------------------- запуск

    /** here — поставить прямо здесь (оператор рядом, тест); null — случайная точка. */
    static EventManager.Started start(MinecraftServer server, BossType type, int ticks, @Nullable BlockPos here) {
        return start(server, type, ticks, here, new CompoundTag());
    }

    static EventManager.Started start(MinecraftServer server, BossType type, int ticks, @Nullable BlockPos here, CompoundTag data) {
        if (server.overworld().getDifficulty() == Difficulty.PEACEFUL) {
            return EventManager.Started.fail(Component.translatable("vivacore.event.error.peaceful"));
        }
        data.putString(TYPE, type.id());
        Component error = EventManager.conflict(server, EventKind.BOSS, data);
        if (error != null) return EventManager.Started.fail(error);
        BlockPos pos = here != null ? here : randomPlace(server.overworld(), server.overworld().getRandom());
        data.putInt(X, pos.getX());
        data.putInt(Z, pos.getZ());
        if (here != null) data.putInt(Y, here.getY());
        return EventManager.start(server, EventKind.BOSS, ticks, data);
    }

    /** Случайная точка на суше в кольце events.boss.minDistance–maxDistance от спавна, не у чужого дома и не за границей мира. */
    static BlockPos randomPlace(ServerLevel level, RandomSource random) {
        SitePlanner.LandTest land = SitePlanner.biomeLand(level);
        double min = VivaConfig.bossMinDistance(), max = Math.max(min, VivaConfig.bossMaxDistance());
        BlockPos pos = level.getSharedSpawnPos();
        for (int i = 0; i < 200; i++) {
            pos = SitePlanner.point(level.getSharedSpawnPos(), random.nextDouble() * Mth.TWO_PI, min + random.nextDouble() * (max - min));
            if (level.getWorldBorder().isWithinBounds(pos) && land.isLand(pos.getX(), pos.getZ()) && !nearHome(level, pos)) return pos;
        }
        VivaCore.LOGGER.warn("Viva Core: суша для босса не нашлась, берём последнюю точку {} {}", pos.getX(), pos.getZ());
        return pos;
    }

    private static boolean nearHome(ServerLevel level, BlockPos pos) {
        double r = VivaConfig.bossHomeDistance();
        for (HomeData.Home h : HomeData.get(level.getServer()).homes()) {
            GlobalPos home = h.pos();
            if (home != null && home.dimension() == level.dimension()
                    && Math.hypot(home.pos().getX() - pos.getX(), home.pos().getZ() - pos.getZ()) < r) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- босс

    @Override
    void tick(MinecraftServer server, ActiveEvent e) {
        if (server.getTickCount() % 20 != 0) return;
        if (e.data().hasUUID(BOSS)) {
            if (boss(server, e) instanceof Mob m) {
                notice(m);
                if (Defence.mine(e.data())) seen(server, e, m);
            } else if (Defence.mine(e.data())) {
                lost(server, e);
            }
            return;
        }
        ServerLevel level = server.overworld();
        BlockPos at = new BlockPos(e.data().getInt(X), 64, e.data().getInt(Z));
        if (level.isPositionEntityTicking(at)) spawn(level, e, at);
    }

    private static final String LOST = "lost";

    /** Босс обороны на месте: запомнить, где, — искать его будут здесь. */
    private static void seen(MinecraftServer server, ActiveEvent e, Mob m) {
        e.data().remove(LOST);
        e.data().putInt(X, m.getBlockX());
        e.data().putInt(Z, m.getBlockZ());
        EventData.get(server).setDirty();
    }

    /**
     * Босса обороны нет, хотя его место рядом с игроками тикает (сервер упал и не сохранил его, чужой мод или команда убрали):
     * через полминуты ставим заново, иначе цепочка встала бы навсегда.
     */
    static void lost(MinecraftServer server, ActiveEvent e) {
        ServerLevel level = server.overworld();
        BlockPos at = announced(e);
        if (!level.isPositionEntityTicking(at) || level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), -1, false) == null) return;
        int n = e.data().getInt(LOST) + 1;
        e.data().putInt(LOST, n);
        if (n < 30) return;
        VivaCore.LOGGER.warn("Viva Core: босс обороны у {} {} пропал, ставим заново", at.getX(), at.getZ());
        e.data().remove(LOST);
        e.data().remove(BOSS);
        EventData.get(server).setDirty();
    }

    /** Босс обороны не уходит: у охоты на него нет срока. */
    @Override
    boolean ownTimer(ActiveEvent e) {
        return Defence.mine(e.data());
    }

    @Override
    int hudRemaining(ActiveEvent e) {
        return Defence.mine(e.data()) ? -1 : super.hudRemaining(e);
    }

    @Override
    public Component remainingText(ActiveEvent e) {
        return Defence.mine(e.data()) ? Component.translatable("vivacore.event.until_won") : super.remainingText(e);
    }

    /** Босс чует игрока и без прямой видимости: в лесу и за холмом он иначе стоял, пока его не ранят (docs/event-bench.md). */
    static boolean notice(Mob boss) {
        if (!boss.isAlive() || boss.getTarget() != null && boss.getTarget().isAlive()) return false;
        Player p = boss.level().getNearestPlayer(boss.getX(), boss.getY(), boss.getZ(), VivaConfig.bossNotice(),
                x -> x instanceof net.minecraft.server.level.ServerPlayer s && s.isAlive() && !dev.rezus.vivacore.builder.Builder.untouchable(s));
        if (p == null) return false;
        boss.setTarget(p);
        return true;
    }

    /** Объявленное место (высота неизвестна, пока чанк не загружен). */
    static BlockPos announced(ActiveEvent e) {
        return new BlockPos(e.data().getInt(X), 64, e.data().getInt(Z));
    }

    /** Для стенда: перенести ещё не поставленного босса. */
    static void moveHere(ActiveEvent e, BlockPos at) {
        e.data().putInt(X, at.getX());
        e.data().putInt(Z, at.getZ());
    }

    private static void spawn(ServerLevel level, ActiveEvent e, BlockPos at) {
        BossType type = BossType.byId(e.data().getString(TYPE));
        Mob boss = type != null && type.entity().create(level) instanceof Mob m ? m : null;
        if (boss == null) {
            VivaCore.LOGGER.warn("Viva Core: босс «{}» не создаётся — проверьте events.boss.types", e.data().getString(TYPE));
            EventManager.end(level.getServer(), e, End.FAILED);
            return;
        }
        Vec3 pos = e.data().contains(Y) ? Vec3.atBottomCenterOf(at.atY(e.data().getInt(Y))) : ground(level, boss, at);
        boss.moveTo(pos.x, pos.y, pos.z, level.getRandom().nextFloat() * 360, 0);
        boss.getPersistentData().putInt(TAG, e.id());
        boss.getPersistentData().putBoolean(dev.rezus.vivacore.army.Reach.TAG, true); // игрока на крыше и в небе достаёт обломками
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(boss.blockPosition()), MobSpawnType.EVENT, null);
        if (boss instanceof OrionMachine machine) {
            machine.keepAfterCancel(); // босс ивента живёт, даже если программа отменена
            machine.setSick(Defence.mine(e.data())); // в финале обороны он болен: заражённые машины ему свои
        }
        boss.setPersistenceRequired();
        boss.setGlowingTag(VivaConfig.bossGlowing());
        // модификатор, а не базовое значение: машина ОРИОНа при каждой загрузке ставит базу из своего конфига
        AttributeInstance health = boss.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.addOrReplacePermanentModifier(new AttributeModifier(HEALTH, type.health() - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        boss.setHealth(boss.getMaxHealth());
        if (!level.addFreshEntity(boss)) return; // чужой мод не пустил — попробуем через секунду
        e.data().putUUID(BOSS, boss.getUUID());
        EventData.get(level.getServer()).setDirty();
        VivaCore.LOGGER.info("Viva Core: босс {} поставлен: {} (здоровье {})", type.id(), boss.blockPosition().toShortString(), boss.getMaxHealth());
    }

    /** Сухое свободное место на поверхности не дальше 12 блоков от точки; не нашлось — сама точка. */
    private static Vec3 ground(ServerLevel level, Mob boss, BlockPos at) {
        RandomSource random = level.getRandom();
        for (int i = 0; i < 64; i++) {
            int x = at.getX() + (i == 0 ? 0 : random.nextInt(25) - 12), z = at.getZ() + (i == 0 ? 0 : random.nextInt(25) - 12);
            BlockPos p = top(level, x, z);
            Vec3 v = Vec3.atBottomCenterOf(p);
            if (level.getFluidState(p.below()).isEmpty() && level.getFluidState(p).isEmpty()
                    && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)
                    && level.noCollision(boss, boss.getType().getDimensions().makeBoundingBox(v))) return v;
        }
        return Vec3.atBottomCenterOf(top(level, at.getX(), at.getZ()));
    }

    private static BlockPos top(ServerLevel level, int x, int z) {
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    @Nullable
    static Entity boss(MinecraftServer server, ActiveEvent e) {
        return e.data().hasUUID(BOSS) ? server.overworld().getEntity(e.data().getUUID(BOSS)) : null;
    }

    @Nullable
    private static ActiveEvent eventOf(MinecraftServer server, Entity entity) {
        int id = entity.getPersistentData().getInt(TAG);
        return id == 0 ? null : EventData.get(server).byId(id);
    }

    /**
     * Босс из выгруженного чанка, чей ивент уже кончился, или двойник: сервер упал, чанк с боссом сохранился, а ивент — нет.
     * Ивент ещё не знает босса — этот и есть он; знает другого — лишний.
     */
    static boolean staleOnLoad(MinecraftServer server, Entity entity) {
        if (!entity.getPersistentData().contains(TAG)) return false;
        ActiveEvent e = eventOf(server, entity);
        if (e == null || e.kind() != EventKind.BOSS) return true;
        if (!e.data().hasUUID(BOSS)) {
            e.data().putUUID(BOSS, entity.getUUID());
            EventData.get(server).setDirty();
        }
        return !e.data().getUUID(BOSS).equals(entity.getUUID());
    }

    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        ActiveEvent e = eventOf(level.getServer(), mob);
        if (e == null) return;
        Entity killer = event.getSource().getEntity();
        Player player = killer instanceof Player p ? p : mob.getKillCredit() instanceof Player p ? p : null;
        if (player != null) e.data().putString(KILLER, player.getGameProfile().getName());
        reward(level, mob, player, e);
        EventManager.end(level.getServer(), e, End.WON);
    }

    private static void reward(ServerLevel level, Mob boss, @Nullable Player killer, ActiveEvent e) {
        BossType type = BossType.byId(e.data().getString(TYPE));
        if (type == null) return;
        LootParams.Builder params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, boss.position())
                .withOptionalParameter(LootContextParams.THIS_ENTITY, killer);
        if (killer != null) params.withLuck(killer.getLuck());
        level.getServer().reloadableRegistries().getLootTable(type.loot())
                .getRandomItems(params.create(LootContextParamSets.CHEST)).forEach(boss::spawnAtLocation);
    }

    @Override
    void onEnd(MinecraftServer server, ActiveEvent e, End reason) {
        if (reason == End.WON) return;
        if (boss(server, e) instanceof Entity boss) ZombieEvent.vanish(server.overworld(), boss);
    }

    // ---------------------------------------------------------------- тексты

    /** Разные боссы одновременно — можно, один и тот же — нет. */
    @Nullable
    @Override
    Component sameKindConflict(ActiveEvent other, CompoundTag data) {
        return other.data().getString(TYPE).equals(data.getString(TYPE)) ? super.sameKindConflict(other, data) : null;
    }

    @Override
    String icon(ActiveEvent e) {
        BossType type = BossType.byId(e.data().getString(TYPE));
        return type == null ? "" : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type.entity()).toString();
    }

    private static Component name(ActiveEvent e) {
        BossType type = BossType.byId(e.data().getString(TYPE));
        return type != null ? type.entity().getDescription() : Component.literal(e.data().getString(TYPE));
    }

    /** Место: координаты или сторона света от спавна (настройка events.boss.announce). */
    static Component place(BlockPos spawn, int x, int z, Announce mode) {
        if (mode == Announce.COORDS) return Component.translatable("vivacore.event.boss.coords", x, z);
        int dx = x - spawn.getX(), dz = z - spawn.getZ();
        int side = Math.floorMod(Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8);
        long about = Math.max(1, Math.round(Math.hypot(dx, dz) / 500)) * 500;
        return Component.translatable("vivacore.event.boss.direction", Component.translatable("vivacore.event.side." + SIDES[side]), about);
    }

    private static Component place(ActiveEvent e) {
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        BlockPos spawn = server == null ? BlockPos.ZERO : server.overworld().getSharedSpawnPos();
        return place(spawn, e.data().getInt(X), e.data().getInt(Z), VivaConfig.bossAnnounce());
    }

    @Override
    public Component title(ActiveEvent e) {
        return Component.translatable("vivacore.event.boss", name(e), place(e));
    }

    @Override
    Component startMessage(ActiveEvent e) {
        if (Defence.mine(e.data())) return defence(e, "").copy().append("\n").append(Component.translatable("vivacore.event.boss.start.defence", name(e), place(e)));
        return Component.translatable("vivacore.event.boss.start", name(e), place(e), EventText.daysText(EventText.days(e.total())));
    }

    /** Слова финала обороны о титане и вертолёте. */
    private static Component defence(ActiveEvent e, String when) {
        return Component.translatable("vivacore.defence." + (e.data().getString(TYPE).equals("gunship") ? "gunship" : "titan") + when);
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        if (reason == End.STOPPED) return Component.translatable("vivacore.event.boss.end.stopped", name(e));
        if (reason != End.WON) return Component.translatable("vivacore.event.boss.end.left", name(e));
        String killer = e.data().getString(KILLER);
        Component won = killer.isEmpty() ? Component.translatable("vivacore.event.boss.end.dead", name(e))
                : Component.translatable("vivacore.event.boss.end.killed", name(e), killer);
        return Defence.mine(e.data()) ? won.copy().append("\n").append(defence(e, ".done")) : won;
    }
}
