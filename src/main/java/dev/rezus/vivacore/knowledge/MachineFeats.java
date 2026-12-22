package dev.rezus.vivacore.knowledge;

import com.simibubi.create.Create;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.schedule.ScheduleRuntime;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.compat.CbcCompat;
import dev.rezus.vivacore.compat.SableCompat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Подвиги машин (часть Б, docs/knowledge/part-b.md, раздел 3): у каждого свой замер. Корабль, подлодка, поезд и сеть Create
 * сверяются вместе с остальными раз в {@code knowledge.featCheckSeconds} и только у того, кому подвиг ещё нужен; пушка — по
 * выстрелу и попаданию. Номера в «09 Тесты» нет — {@code PartBGameTests}.
 */
final class MachineFeats {
    private MachineFeats() {}

    static void register(IEventBus bus) {
        if (!ModList.get().isLoaded("createbigcannons")) return;
        bus.addListener(MachineFeats::onShot);
        bus.addListener(MachineFeats::onHit);
    }

    /** Замер одной сверки: корабль сдвигается один раз, сколько бы подвигов о нём ни спросили. */
    static final class Sample {
        private boolean ready;
        @Nullable
        private SableCompat.Ship ship;
        private Move move = Move.NONE;

        void take(ServerPlayer p, Knowledge k, double seconds) {
            Feat f = k.feat();
            FeatProgress done = p.getData(dev.rezus.vivacore.VivaRegistries.FEAT_PROGRESS);
            switch (f.type()) {
                case SHIP_DISTANCE -> {
                    ship(p);
                    if (move.path >= 1 && move.speed <= f.number("max_step", 100)) done.add(k.id(), move.path);
                }
                case SHIP_ALTITUDE -> {
                    ship(p);
                    if (move.landed > 0 && move.touch <= f.number("land_speed", 8)) done.best(k.id(), move.landed);
                }
                case DEPTH -> {
                    ship(p);
                    if (ship != null) done.best(k.id(), depth(p.serverLevel(), SableCompat.toWorld(p.level(), p.position()), ship.box()));
                }
                case TRAIN_DISTANCE -> {
                    double way = trainPath(p.getUUID(), seconds);
                    if (way > 0) done.add(k.id(), way);
                }
                case PASSENGER_DISTANCE -> {
                    if (p.getVehicle() instanceof CarriageContraptionEntity c && c.getCarriage() != null && c.getCarriage().train != null) {
                        double way = Math.abs(c.getCarriage().train.speed) * 20 * seconds;
                        if (way > 0) done.add(k.id(), way);
                    }
                }
                case STRESS -> {
                    double su = stress(p);
                    if (su > 0) done.best(k.id(), su);
                }
                default -> { }
            }
        }

        private void ship(ServerPlayer p) {
            if (ready) return;
            ready = true;
            ship = SableCompat.ship(p);
            if (ship == null) {
                FLIGHTS.remove(p);
                return;
            }
            move = FLIGHTS.computeIfAbsent(p, x -> new Flight()).next(ship.id(), ship.pos(), airborne(p.level(), ship.box()), p.level().getGameTime());
        }
    }

    // --- корабль ---

    /**
     * @param path   сколько корабль прошёл в воздухе с прошлой сверки
     * @param speed  с какой скоростью, блоков в секунду
     * @param landed сел: самая большая высота этого полёта, 0 — не садился
     * @param touch  скорость перед касанием
     */
    record Move(double path, double speed, double landed, double touch) {
        static final Move NONE = new Move(0, 0, 0, 0);
    }

    private static final Map<ServerPlayer, Flight> FLIGHTS = new WeakHashMap<>();

    /** Полёт игрока на одном корабле между сверками. Меряется сдвиг самого корабля, а не шаги по палубе. */
    static final class Flight {
        @Nullable
        private UUID ship;
        private Vec3 last = Vec3.ZERO;
        private long time;
        private boolean air;
        private double peak, speed;

        Move next(UUID id, Vec3 pos, boolean flying, long now) {
            boolean same = id.equals(ship) && now > time;
            double way = same ? pos.distanceTo(last) : 0, v = same ? way * 20 / (now - time) : 0;
            boolean was = same && air;
            Move out = Move.NONE;
            if (!same) peak = speed = 0;
            if (flying) {
                peak = Math.max(peak, pos.y);
                if (was) out = new Move(way, v, 0, 0);
                speed = v;
            } else if (was) {
                out = new Move(way, v, peak, speed);
                peak = speed = 0;
            }
            ship = id;
            last = pos;
            time = now;
            air = flying;
            return out;
        }
    }

    /** Под днищем два блока воздуха — в середине и на полпути к краям. На земле, на воде и у машины на колёсах это не так. */
    static boolean airborne(Level level, AABB box) {
        Vec3 c = box.getCenter();
        double dx = box.getXsize() / 4, dz = box.getZsize() / 4;
        for (int i = 0; i < 5; i++) {
            double x = c.x + (i == 1 ? dx : i == 2 ? -dx : 0), z = c.z + (i == 3 ? dz : i == 4 ? -dz : 0);
            for (int down = 1; down <= 2; down++) {
                if (!level.getBlockState(BlockPos.containing(x, box.minY + 0.5 - down, z)).isAir()) return false;
            }
        }
        return true;
    }

    /** Сколько воды над игроком в корабле: считается от крыши корпуса вверх (внутри воздух). 0 — корпус не под водой. */
    static double depth(ServerLevel level, Vec3 player, AABB ship) {
        BlockPos.MutableBlockPos at = BlockPos.containing(player.x, Math.max(ship.maxY, player.y) + 1, player.z).mutable();
        if (!level.getFluidState(at).is(FluidTags.WATER)) return 0;
        while (at.getY() < level.getMaxBuildHeight() && level.getFluidState(at).is(FluidTags.WATER)) at.move(0, 1, 0);
        return at.getY() - player.y;
    }

    // --- Create ---

    /** Путь поездов игрока по расписанию за время сверки. Стоящий, сошедший с рельсов и ведомый рукой — не в счёт. */
    static double trainPath(UUID owner, double seconds) {
        double way = 0;
        for (Train t : Create.RAILWAYS.trains.values()) {
            if (!owner.equals(t.owner) || t.derailed || t.runtime.getSchedule() == null || t.runtime.paused || t.runtime.completed
                    || t.runtime.state != ScheduleRuntime.State.IN_TRANSIT) continue;
            way += Math.abs(t.speed) * 20 * seconds;
        }
        return way;
    }

    /** Нагрузка сети Create, на которую смотрит игрок; 0 — не сеть, стоит или перегружена. */
    static double stress(ServerPlayer p) {
        if (!(p.pick(p.blockInteractionRange(), 1, false) instanceof BlockHitResult hit)) return 0;
        return p.level().getBlockEntity(hit.getBlockPos()) instanceof KineticBlockEntity be ? stress(be) : 0;
    }

    static double stress(KineticBlockEntity be) {
        return !be.hasNetwork() || be.isOverStressed() || be.getSpeed() == 0 ? 0 : be.getOrCreateNetwork().calculateStress();
    }

    // --- большая пушка ---

    /** Снаряд в полёте. У снарядов и урона Big Cannons нет хозяина, поэтому стрелок — ближайший к пушке игрок в миг выстрела. */
    private record Shot(Entity shell, Vec3 from, UUID gunner, long until) {}

    private static final List<Shot> SHOTS = new ArrayList<>();

    private static void onShot(EntityJoinLevelEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || e.loadedFromDisk() || !VivaConfig.knowledgeEnabled() || !CbcCompat.isBigShell(e.getEntity())) return;
        shot(level, e.getEntity());
    }

    static void shot(ServerLevel level, Entity shell) {
        long now = level.getServer().getTickCount();
        SHOTS.removeIf(s -> s.until < now || s.shell.isRemoved());
        Vec3 from = SableCompat.toWorld(level, shell.position());
        double r = VivaConfig.knowledgeFeatGunnerRadius();
        ServerPlayer best = null;
        double near = r * r;
        for (ServerPlayer p : level.players()) {
            double d = p.isSpectator() ? Double.MAX_VALUE : SableCompat.toWorld(level, p.position()).distanceToSqr(from);
            if (d <= near) {
                near = d;
                best = p;
            }
        }
        if (best != null) SHOTS.add(new Shot(shell, from, best.getUUID(), now + 20 * 120));
    }

    private static void onHit(LivingDamageEvent.Post e) {
        LivingEntity hurt = e.getEntity();
        if (SHOTS.isEmpty() || hurt instanceof Player || !(hurt.level() instanceof ServerLevel level)) return;
        if (e.getSource().typeHolder().unwrapKey().filter(t -> t.location().getNamespace().equals("createbigcannons")).isEmpty()) return;
        hit(level, hurt);
    }

    /** Чей снаряд попал: тот, чей путь за этот тик прошёл рядом с целью. */
    static void hit(ServerLevel level, LivingEntity hurt) {
        Shot by = null;
        double near = 16 * 16;
        for (Shot s : SHOTS) {
            if (s.shell.level() != level) continue;
            double d = toPath(hurt.position(), s.shell.position().subtract(s.shell.getDeltaMovement()), s.shell.getDeltaMovement().scale(2));
            if (d <= near) {
                near = d;
                by = s;
            }
        }
        if (by == null) return;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(by.gunner);
        if (p == null) p = Feats.OFF_LIST.get(by.gunner);
        if (p == null) return;
        for (Knowledge k : KnowledgeManager.index(p.server).feats()) {
            Feat f = k.feat();
            if (f.type() != Feat.Type.CANNON_RANGE || KnowledgeManager.knows(p.getUUID(), k) || f.flag("enemies_only") && !Feats.enemy(hurt)) continue;
            p.getData(dev.rezus.vivacore.VivaRegistries.FEAT_PROGRESS).best(k.id(), by.from.distanceTo(hurt.position()));
            if (Feats.done(p, k)) Learning.learn(p, k);
        }
    }

    private static double toPath(Vec3 point, Vec3 start, Vec3 way) {
        double len = way.lengthSqr();
        double t = len < 1.0E-6 ? 0 : Mth.clamp(point.subtract(start).dot(way) / len, 0, 1);
        return start.add(way.scale(t)).distanceToSqr(point);
    }
}
