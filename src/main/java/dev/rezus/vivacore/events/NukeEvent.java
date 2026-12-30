package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.missile.BallisticMissile;
import dev.rezus.vivacore.missile.MissileRegistry;
import dev.rezus.vivacore.missile.WarheadBlock;
import dev.rezus.vivacore.shield.Shields;
import dev.rezus.vivacore.shield.ShieldTier;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * «Ядерный удар» ОРИОНа по координатам игрока (задача 22, п. 3; заметка 18, «Решения Батыра (18.12, 18:51)»).
 * Отсчёт countdownDays (игровые дни, или реальные при realTime) с напоминаниями: каждый день, за
 * defence.soonMinutes, за минуту и за 10 секунд.
 * На нуле взлетает ракета ({@link BallisticMissile}): летит из объявленного при запуске направления, её видят радары
 * Create: Radars и сбивает снаряд-перехватчик. Сбили — падает и остаётся неразорвавшейся боеголовкой
 * ({@link WarheadBlock}), события больше нет; сигнал редстоуна на боеголовку — взрыв ({@link #detonateWarhead}).
 * Долетела: щиты у цели греются (малый и средний перегреваются и пропускают взрыв, большой держит), через 5 тиков —
 * взрыв силы power. Потом falloutDays дней радиация в radiationRadius: эффект Create Nuclear (createnuclear:radiation —
 * урон и защиту костюмом считает его мод), без него — своё отравление и слабость без полного комплекта из
 * fallbackProtection. Щит радиацию по умолчанию не держит. Отмена программы ОРИОНа удар не снимает:
 * последнюю ракету досчитывает заражение ({@link Defence}).
 * Номера в «09 Тесты» нет — EventGameTests22.nuke*.
 */
public final class NukeEvent extends EventLogic {
    static final String X = "x", Z = "z", WHO = "who", PHASE = "phase", AT = "at", DEADLINE = "deadline";
    /** Азимут, откуда летит (градусы по часовой от севера); высота цели; тиков полёта; перехватчиков попало. */
    static final String AZIMUTH = "azimuth", Y = "y", FLOWN = "flown", HITS = "hits",
            DISTANCE = "distance", HEIGHT = "height", SPEED = "speed";
    /** Взрыв неразорвавшейся боеголовки: точка задана блоком, отмена ОРИОНа не мешает. */
    static final String WARHEAD = "warhead";
    /** Падение сбитой ракеты: место и скорость; итог — где воткнулась. */
    private static final String FX = "fx", FY = "fy", FZ = "fz", VX = "vx", VY = "vy", VZ = "vz", LANDED = "landed";
    static final int COUNTDOWN = 0, DETONATING = 1, FALLOUT = 2, FLIGHT = 3, FALLING = 4;
    /** Прошёл ли ровно ещё один день отсчёта. Сразу после объявления — нет: о сроке только что сказали. */
    static boolean newDay(int before, int now) {
        return Math.ceilDiv(before, EventText.DAY) != Math.ceilDiv(now, EventText.DAY);
    }

    private static final int[] REMIND = {1200, 200};
    private static final String[] SIDES = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

    /** Чанки, которые событие держит загруженными: цель со щитами и чанки под ракетой. Сам снимается через 3 секунды. */
    private static final TicketType<ChunkPos> TICKET = TicketType.create("vivacore_missile", Comparator.comparingLong(ChunkPos::toLong), 60);
    /** Ракеты в мире: номер события → сущность. Полёт ведёт событие, сущность ставится заново, если пропала. */
    private static final Map<Integer, BallisticMissile> MISSILES = new HashMap<>();

    static EventManager.Started start(MinecraftServer server, String who, BlockPos target, int days) {
        return start(server, who, target, days, -1);
    }

    /** @param azimuth откуда прилетит, градусы по часовой от севера; меньше нуля — случайно */
    static EventManager.Started start(MinecraftServer server, String who, BlockPos target, int days, int azimuth) {
        return start(server, who, target, days, azimuth, new CompoundTag());
    }

    static EventManager.Started start(MinecraftServer server, String who, BlockPos target, int days, int azimuth, CompoundTag data) {
        if (RaidEvent.village(server, GlobalPos.of(Level.OVERWORLD, target))) {
            return EventManager.Started.fail(Component.translatable("vivacore.event.error.village"));
        }
        data.putInt(X, target.getX());
        data.putInt(Z, target.getZ());
        data.putString(WHO, who);
        data.putInt(PHASE, COUNTDOWN);
        // путь фиксируется при объявлении: правка конфига во время полёта не должна перекидывать ракету
        data.putDouble(DISTANCE, VivaConfig.missileDistance());
        data.putDouble(HEIGHT, VivaConfig.missileHeight());
        data.putDouble(SPEED, VivaConfig.missileSpeed());
        data.putInt(AZIMUTH, azimuth >= 0 ? azimuth % 360 : server.overworld().random.nextInt(360));
        if (VivaConfig.nukeRealTime() && !Defence.mine(data)) data.putLong(DEADLINE, System.currentTimeMillis() + days * 86_400_000L);
        return EventManager.start(server, EventKind.NUKE, days * EventText.DAY, data);
    }

    static int phase(ActiveEvent e) {
        return e.data().getInt(PHASE);
    }

    /** Взорвать боеголовку: тот же удар в этой точке — щиты греются, через 5 тиков взрыв, потом радиация. */
    public static void detonateWarhead(ServerLevel level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        if (level != server.overworld()) { // радиация считается только в верхнем мире — вне его просто взрыв
            level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, (float) VivaConfig.nukePower(), VivaConfig.nukeFire(),
                    Level.ExplosionInteraction.TNT);
            return;
        }
        CompoundTag data = new CompoundTag();
        data.putInt(X, pos.getX());
        data.putInt(Y, pos.getY());
        data.putInt(Z, pos.getZ());
        data.putBoolean(WARHEAD, true);
        ActiveEvent e = EventManager.start(server, EventKind.NUKE, 5, data).event();
        if (e != null) arm(server, e);
    }

    static boolean warhead(CompoundTag data) {
        return data.getBoolean(WARHEAD);
    }

    /** Боеголовку можно взорвать и пока идёт другой удар. */
    @Nullable
    @Override
    Component sameKindConflict(ActiveEvent other, CompoundTag data) {
        return warhead(data) || warhead(other.data()) ? null : super.sameKindConflict(other, data);
    }

    /** «с северо-востока» — сторона света по азимуту. */
    static Component side(ActiveEvent e) {
        return Component.translatable("vivacore.event.from." + SIDES[Math.floorMod(Math.round(e.data().getInt(AZIMUTH) / 45f), 8)]);
    }

    static BlockPos target(ServerLevel level, ActiveEvent e) {
        int x = e.data().getInt(X), z = e.data().getInt(Z);
        if (warhead(e.data())) return new BlockPos(x, e.data().getInt(Y), z);
        level.getChunk(x >> 4, z >> 4); // загрузить, иначе высота неизвестна
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    @Override
    boolean ownTimer() {
        return true;
    }

    @Override
    void tick(MinecraftServer server, ActiveEvent e) {
        // последняя ракета обороны без игроков не летит: отсчёт, полёт и взрыв их дожидаются
        if (Defence.mine(e.data()) && phase(e) != FALLOUT && dev.rezus.vivacore.builder.Builder.players(server) == 0) return;
        switch (phase(e)) {
            case COUNTDOWN -> countdown(server, e);
            case FLIGHT -> flight(server, e);
            case FALLING -> falling(server, e);
            case DETONATING -> {
                keepTarget(server.overworld(), e);
                if (server.overworld().getGameTime() >= e.data().getLong(AT)) detonate(server, e);
            }
            default -> fallout(server, e);
        }
    }

    private static void countdown(MinecraftServer server, ActiveEvent e) {
        int before = e.remaining();
        if (e.data().contains(DEADLINE)) {
            long ms = e.data().getLong(DEADLINE) - System.currentTimeMillis();
            e.setRemaining((int) Math.max(0, Math.min(Integer.MAX_VALUE, ms / 50)));
        } else if (!VivaConfig.eventsPauseWhenEmpty() || dev.rezus.vivacore.builder.Builder.players(server) > 0) {
            e.setRemaining(before - 1);
        }
        EventData.get(server).setDirty();
        int now = e.remaining();
        boolean remind = now > 0 && newDay(before, now);
        for (int r : REMIND) remind |= before > r && now <= r;
        int soon = VivaConfig.defenceSoonMinutes() * 1200;
        remind |= before > soon && now <= soon;
        if (remind) {
            EventManager.broadcast(server, Component.translatable("vivacore.event.nuke.remind", e.data().getInt(X), e.data().getInt(Z),
                    EventText.span(now), side(e), e.data().getInt(AZIMUTH)).withStyle(net.minecraft.ChatFormatting.RED));
        }
        if (now <= 0) launch(server, e);
    }

    // ---------------------------------------------------------------- полёт

    /** Путь: горизонтально на высоте missileHeight над целью, за столько же блоков до неё — пике под 45°. */
    record Path(Vec3 start, Vec3 knee, Vec3 end, double speed) {
        static Path of(ActiveEvent e, double groundY) {
            double a = Math.toRadians(e.data().getInt(AZIMUTH)), dx = Math.sin(a), dz = -Math.cos(a);
            CompoundTag d = e.data();
            boolean fixed = d.contains(SPEED); // без записи — событие из сохранения до ракет
            double height = fixed ? d.getDouble(HEIGHT) : VivaConfig.missileHeight();
            double far = Math.max(height + 1, fixed ? d.getDouble(DISTANCE) : VivaConfig.missileDistance());
            Vec3 end = new Vec3(e.data().getInt(X) + 0.5, groundY, e.data().getInt(Z) + 0.5);
            return new Path(end.add(dx * far, height, dz * far), end.add(dx * height, height, dz * height), end, fixed ? d.getDouble(SPEED) : VivaConfig.missileSpeed());
        }

        double length() {
            return start.distanceTo(knee) + knee.distanceTo(end);
        }

        int ticks() {
            return (int) Math.ceil(length() / speed);
        }

        /** Где ракета через столько тиков после пуска. */
        Vec3 at(int ticks) {
            double s = ticks * speed, cruise = start.distanceTo(knee);
            return s < cruise ? start.lerp(knee, s / cruise) : knee.lerp(end, Math.min(1, (s - cruise) / knee.distanceTo(end)));
        }

        Vec3 velocity(int ticks) {
            return (ticks * speed < start.distanceTo(knee) ? knee.subtract(start) : end.subtract(knee)).normalize().scale(speed);
        }
    }

    static Path path(ActiveEvent e) {
        return Path.of(e, e.data().getInt(Y));
    }

    /** Отсчёт кончился: взлёт. Высота цели — сейчас, чтобы путь не прыгал. */
    static void launch(MinecraftServer server, ActiveEvent e) {
        ServerLevel level = server.overworld();
        if (!e.data().contains(AZIMUTH)) e.data().putInt(AZIMUTH, level.random.nextInt(360)); // сохранение до ракет
        e.data().putInt(Y, target(level, e).getY());
        e.data().putInt(FLOWN, 0);
        e.data().putInt(PHASE, FLIGHT);
        Path path = path(e);
        e.setTotal(path.ticks());
        e.setRemaining(path.ticks());
        EventData.get(server).setDirty();
        keepTarget(level, e);
        for (ServerPlayer p : level.players()) p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 64f, 0.6f);
        EventManager.broadcast(server, Component.translatable("vivacore.event.nuke.launch", e.data().getInt(X), e.data().getInt(Z), side(e),
                path.ticks() / 20).withStyle(net.minecraft.ChatFormatting.DARK_RED));
        EventManager.syncHud(server);
        VivaCore.LOGGER.info("Viva Core: ракета взлетела — цель {} {}, азимут {}, тиков полёта: {}", e.data().getInt(X), e.data().getInt(Z),
                e.data().getInt(AZIMUTH), path.ticks());
    }

    private static void flight(MinecraftServer server, ActiveEvent e) {
        ServerLevel level = server.overworld();
        Path path = path(e);
        int flown = e.data().getInt(FLOWN) + 1;
        e.data().putInt(FLOWN, flown);
        e.setRemaining(Math.max(0, path.ticks() - flown));
        EventData.get(server).setDirty();
        keepTarget(level, e);
        Vec3 pos = path.at(flown), velocity = path.velocity(flown);
        keepPath(level, pos, velocity);
        if (flown % 20 == 0) EventManager.syncHud(server);
        if (flown >= path.ticks()) {
            remove(e);
            arm(server, e);
            return;
        }
        BallisticMissile m = missile(level, e, pos);
        if (m == null) return;
        m.fly(pos, velocity);
        int hits = m.takeHits();
        if (hits > 0) intercepted(server, e, pos, velocity, hits);
    }

    /** Попали перехватчики: хватило — ракета падает. */
    static void intercepted(MinecraftServer server, ActiveEvent e, Vec3 pos, Vec3 velocity, int hits) {
        CompoundTag d = e.data();
        d.putInt(HITS, d.getInt(HITS) + hits);
        if (d.getInt(HITS) < VivaConfig.interceptHits()) return;
        d.putInt(PHASE, FALLING);
        d.putDouble(FX, pos.x);
        d.putDouble(FY, pos.y);
        d.putDouble(FZ, pos.z);
        d.putDouble(VX, velocity.x);
        d.putDouble(VY, velocity.y);
        d.putDouble(VZ, velocity.z);
        EventData.get(server).setDirty();
        BallisticMissile m = MISSILES.get(e.id());
        if (m != null) m.setDowned(true);
        server.overworld().sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y, pos.z, 2, 1, 1, 1, 0);
        EventManager.broadcast(server, Component.translatable("vivacore.event.nuke.intercepted").withStyle(net.minecraft.ChatFormatting.GREEN));
        EventManager.syncHud(server);
    }

    /** Сбитая падает, теряя ход; у земли — боеголовка в грунте и конец события. */
    private static void falling(MinecraftServer server, ActiveEvent e) {
        ServerLevel level = server.overworld();
        CompoundTag d = e.data();
        Vec3 v = new Vec3(d.getDouble(VX) * 0.97, Math.max(-2, d.getDouble(VY) - 0.06), d.getDouble(VZ) * 0.97);
        Vec3 pos = new Vec3(d.getDouble(FX), d.getDouble(FY), d.getDouble(FZ)).add(v);
        keepPath(level, pos, v);
        BlockPos ground = ground(level, pos);
        if (pos.y <= ground.getY()) {
            remove(e);
            land(level, ground, v);
            d.putBoolean(LANDED, true);
            d.putInt(X, ground.getX());
            d.putInt(Y, ground.getY());
            d.putInt(Z, ground.getZ());
            EventManager.end(server, e, End.WON);
            return;
        }
        d.putDouble(FX, pos.x);
        d.putDouble(FY, pos.y);
        d.putDouble(FZ, pos.z);
        d.putDouble(VX, v.x);
        d.putDouble(VY, v.y);
        d.putDouble(VZ, v.z);
        EventData.get(server).setDirty();
        BallisticMissile m = missile(level, e, pos);
        if (m == null) return;
        m.setDowned(true);
        m.fly(pos, v);
    }

    /** Место над твёрдым грунтом под точкой: сквозь деревья, траву и воду. */
    static BlockPos ground(ServerLevel level, Vec3 at) {
        int x = net.minecraft.util.Mth.floor(at.x), z = net.minecraft.util.Mth.floor(at.z);
        level.getChunk(x >> 4, z >> 4);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
        while (p.getY() > level.getMinBuildHeight()) {
            BlockState s = level.getBlockState(p);
            if (!s.canBeReplaced() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS)) break;
            p.move(0, -1, 0);
        }
        return p.above().immutable();
    }

    /** Воткнуть боеголовку: хвостом туда, откуда падала. */
    private static void land(ServerLevel level, BlockPos pos, Vec3 v) {
        level.setBlock(pos, MissileRegistry.WARHEAD.get().defaultBlockState().setValue(WarheadBlock.FACING,
                net.minecraft.core.Direction.getNearest(v.x, 0, v.z).getAxis().isHorizontal()
                        ? net.minecraft.core.Direction.getNearest(v.x, 0, v.z) : net.minecraft.core.Direction.NORTH), 3);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 40, 1, 1, 1, 0.02);
        level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 8f, 0.4f);
        VivaCore.LOGGER.info("Viva Core: ракета сбита, боеголовка — {} {} {}", pos.getX(), pos.getY(), pos.getZ());
    }

    /** Сущность ракеты этого события; пропала (выгрузка чанка, перезапуск) — новая. null — чанк ещё не готов. */
    @Nullable
    private static BallisticMissile missile(ServerLevel level, ActiveEvent e, Vec3 pos) {
        BallisticMissile m = MISSILES.get(e.id());
        if (m != null && !m.isRemoved() && m.level() == level) return m;
        if (!level.areEntitiesLoaded(ChunkPos.asLong(BlockPos.containing(pos)))) return null;
        m = new BallisticMissile(MissileRegistry.MISSILE.get(), level);
        m.setPos(pos);
        m.setOldPosAndRot();
        if (!level.addFreshEntity(m)) return null;
        MISSILES.put(e.id(), m);
        return m;
    }

    /** Ракета события в мире (для тестов и команд). */
    @Nullable
    static BallisticMissile missileOf(ActiveEvent e) {
        BallisticMissile m = MISSILES.get(e.id());
        return m == null || m.isRemoved() ? null : m;
    }

    private static void remove(ActiveEvent e) {
        BallisticMissile m = MISSILES.remove(e.id());
        if (m != null) m.discard();
    }

    static void onServerStopped() {
        MISSILES.clear();
    }

    /** Держать загруженными чанки цели — с запасом на самый большой щит: он может стоять в стороне от точки удара. */
    private static void keepTarget(ServerLevel level, ActiveEvent e) {
        int r = 0;
        for (ShieldTier t : ShieldTier.values()) r = Math.max(r, t.chunkRadius());
        ChunkPos c = new ChunkPos(e.data().getInt(X) >> 4, e.data().getInt(Z) >> 4);
        level.getChunkSource().addRegionTicket(TICKET, c, r + 3, c);
    }

    /** Чанки под ракетой и впереди неё — чтобы она тикала и её видели радары. */
    private static void keepPath(ServerLevel level, Vec3 pos, Vec3 velocity) {
        for (int ahead = 0; ahead <= 60; ahead += 20) {
            ChunkPos c = new ChunkPos(BlockPos.containing(pos.add(velocity.scale(ahead))));
            level.getChunkSource().addRegionTicket(TICKET, c, 3, c);
        }
    }

    // ---------------------------------------------------------------- удар

    /** Ноль: греем щиты у цели, взрыв — через 5 тиков (щиты успеют перегреться и отключиться). */
    static void arm(MinecraftServer server, ActiveEvent e) {
        ServerLevel level = server.overworld();
        BlockPos t = target(level, e);
        int heated = Shields.heatNear(level, Vec3.atCenterOf(t), VivaConfig.nukePower() * 2, VivaConfig.nukeShieldHeat());
        e.data().putInt(PHASE, DETONATING);
        e.data().putLong(AT, level.getGameTime() + 5);
        EventData.get(server).setDirty();
        VivaCore.LOGGER.info("Viva Core: ядерный удар — {} {}, щитов нагрето: {}", t.getX(), t.getZ(), heated);
    }

    static void detonate(MinecraftServer server, ActiveEvent e) {
        ServerLevel level = server.overworld();
        BlockPos t = target(level, e);
        level.explode(null, t.getX() + 0.5, t.getY() + 1, t.getZ() + 0.5, (float) VivaConfig.nukePower(), VivaConfig.nukeFire(),
                Level.ExplosionInteraction.TNT);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, t.getX() + 0.5, t.getY() + 4, t.getZ() + 0.5, 12, 6, 6, 6, 0);
        level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, t.getX() + 0.5, t.getY() + 8, t.getZ() + 0.5, 200, 8, 20, 8, 0.05);
        for (ServerPlayer p : level.players()) {
            p.playNotifySound(SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4f, 0.5f);
            p.playNotifySound(SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 4f, 0.5f);
        }
        EventManager.broadcast(server, Component.translatable("vivacore.event.nuke.boom", t.getX(), t.getZ(),
                (int) VivaConfig.nukeRadiationRadius()).withStyle(net.minecraft.ChatFormatting.DARK_RED));
        if (Defence.mine(e.data())) Defence.exploded(server, e);
        int days = VivaConfig.nukeFalloutDays();
        if (days <= 0 || VivaConfig.nukeRadiationRadius() <= 0) {
            EventManager.end(server, e, End.TIME);
            return;
        }
        e.data().putInt(PHASE, FALLOUT);
        e.setTotal(days * EventText.DAY);
        e.setRemaining(days * EventText.DAY);
        EventData.get(server).setDirty();
        EventManager.syncHud(server);
    }

    private static void fallout(MinecraftServer server, ActiveEvent e) {
        if (!VivaConfig.eventsPauseWhenEmpty() || dev.rezus.vivacore.builder.Builder.players(server) > 0) {
            e.setRemaining(e.remaining() - 1);
            EventData.get(server).setDirty(); // иначе после каждого перезапуска радиация начиналась бы заново
        }
        if (server.getTickCount() % 20 == 0) irradiate(server, e);
        if (e.remaining() <= 0) EventManager.end(server, e, End.TIME);
    }

    /** Радиация игрокам в зоне. @return сколько задето */
    static int irradiate(MinecraftServer server, ActiveEvent e) {
        int n = 0;
        for (ServerPlayer p : EventWorld.survivors(server)) if (expose(e, p)) n++;
        return n;
    }

    /**
     * Один игрок в зоне: эффект Create Nuclear (он сам смотрит на костюм) или своё отравление со слабостью без комплекта.
     * @return true — задет
     */
    static boolean expose(ActiveEvent e, ServerPlayer p) {
        double r = VivaConfig.nukeRadiationRadius();
        double dx = p.getX() - e.data().getInt(X), dz = p.getZ() - e.data().getInt(Z);
        if (dx * dx + dz * dz > r * r) return false;
        if (VivaConfig.nukeShieldBlocksRadiation() && Shields.covers(p.level(), p.position())) return false;
        Holder<MobEffect> radiation = radiationEffect();
        if (radiation != null) {
            p.addEffect(new MobEffectInstance(radiation, 100, 0));
            return true;
        }
        if (suited(p)) return false;
        p.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
        return true;
    }

    /** Эффект радиации из конфига, если такой есть в игре (Create Nuclear). */
    static Holder<MobEffect> radiationEffect() {
        ResourceLocation id = ResourceLocation.tryParse(VivaConfig.nukeRadiationEffect());
        return id == null ? null : BuiltInRegistries.MOB_EFFECT.getHolder(id).map(h -> (Holder<MobEffect>) h).orElse(null);
    }

    /** Полный комплект защиты из fallbackProtection (все 4 части брони). */
    static boolean suited(ServerPlayer p) {
        List<? extends String> rules = VivaConfig.nukeFallbackProtection();
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            String id = BuiltInRegistries.ITEM.getKey(p.getItemBySlot(slot).getItem()).toString();
            boolean ok = false;
            for (String rule : rules) ok |= glob(rule, id);
            if (!ok) return false;
        }
        return true;
    }

    static boolean glob(String rule, String id) {
        return id.matches(("\\Q" + rule + "\\E").replace("*", "\\E.*\\Q"));
    }

    @Override
    void onEnd(MinecraftServer server, ActiveEvent e, End reason) {
        remove(e);
    }

    @Override
    public Component remainingText(ActiveEvent e) {
        return phase(e) == FLIGHT ? Component.translatable("vivacore.event.nuke.seconds", (e.remaining() + 19) / 20) : super.remainingText(e);
    }

    @Override
    public Component title(ActiveEvent e) {
        if (warhead(e.data()) && phase(e) != FALLOUT) return Component.translatable("vivacore.event.nuke.warhead", e.data().getInt(X), e.data().getInt(Z));
        return Component.translatable(phase(e) == FALLOUT ? "vivacore.event.nuke.fallout" : "vivacore.event.nuke",
                e.data().getInt(X), e.data().getInt(Z), side(e));
    }

    @Override
    String icon(ActiveEvent e) {
        return switch (phase(e)) {
            case FALLOUT -> "fallout";
            case FLIGHT, FALLING -> "flight";
            default -> "nuke";
        };
    }

    @Override
    Component startMessage(ActiveEvent e) {
        if (warhead(e.data())) return Component.translatable("vivacore.event.nuke.warhead.start", e.data().getInt(X), e.data().getInt(Z));
        return Component.translatable("vivacore.event.nuke.start", e.data().getString(WHO), e.data().getInt(X), e.data().getInt(Z),
                EventText.span(e.remaining()), side(e), e.data().getInt(AZIMUTH));
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        if (e.data().getBoolean(LANDED)) {
            return Component.translatable("vivacore.event.nuke.end.downed", e.data().getInt(X), e.data().getInt(Y), e.data().getInt(Z));
        }
        if (phase(e) == FALLOUT) return Component.translatable("vivacore.event.nuke.end.clean");
        return Component.translatable("vivacore.event.nuke.end.stopped");
    }
}
