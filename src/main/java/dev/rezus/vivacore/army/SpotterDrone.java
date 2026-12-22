package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Дрон-наводчик «Хатиса» (army.tactics.spotter): берёт игрока под наблюдение и висит над ним на hoverHeight — выше, чем
 * достаёт меч с прыжка и с двух блоков (2 + 1,25 + 1,62 + 3 ≈ 7,9). Пока дрон жив, машины ОРИОНа в shareRange знают,
 * где игрок ({@link OrionMachine#mark}), — даже без прямой видимости и под землёй. Игрок под крышей или под землёй —
 * дрон висит над поверхностью над ним. Безоружный, сбить можно луком, огнестрелом, ракетой. Красный луч наведения
 * виден игроку. Номера в «09 Тесты» нет — SpotterGameTests.
 */
public class SpotterDrone extends FlyingMachine {
    @Nullable
    private UUID watched;
    /** Сообщение игроку «над вами наводчик» — один раз за наблюдение. */
    private boolean announced;
    private double orbit;

    public SpotterDrone(EntityType<? extends SpotterDrone> type, Level level, MachineType machine) {
        super(type, level, machine);
    }

    /** Без цели — патруль; с игроком под наблюдением движение своё (hover), навигация не нужна. */
    @Override
    protected void addMovementGoals() {
        goalSelector.addGoal(2, new PatrolGoal(this));
    }

    /** Взять игрока под наблюдение (команда, отряд /viva test army). */
    public void watch(Player p) {
        if (!p.getUUID().equals(watched)) announced = false;
        watched = p.getUUID();
    }

    @Nullable
    public Player watched() {
        if (watched == null || !(level() instanceof ServerLevel server)) return null;
        Player p = server.getPlayerByUUID(watched);
        return p != null && valid(p) ? p : null;
    }

    private boolean valid(Player p) {
        double lose = VivaConfig.spotterLose();
        return p.isAlive() && !dev.rezus.vivacore.builder.Builder.untouchable(p) && p.level() == level() && p.distanceToSqr(this) <= lose * lose;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide() || isNoAi() || !isAlive() || !(level() instanceof ServerLevel server)) return;
        Player p = watched();
        if (p == null && tickCount % 20 == 0) {
            p = acquire();
            if (p != null) watch(p);
        }
        if (p == null) {
            watched = null;
            return;
        }
        getNavigation().stop();
        hover(p);
        if (tickCount % 20 == 0) {
            share(server, p);
        }
        if (tickCount % 5 == 0) beam(server, p);
        if (!announced && p instanceof ServerPlayer sp) {
            announced = true;
            sp.displayClientMessage(Component.translatable("vivacore.army.spotter"), true);
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 2f, 2f);
        }
    }

    /** Ближайший игрок в acquireRange на прямой видимости. */
    @Nullable
    private Player acquire() {
        double r = VivaConfig.spotterAcquire();
        Player best = null;
        double bestD = r * r;
        for (Player p : level().players()) {
            if (!valid(p)) continue;
            double d = p.distanceToSqr(this);
            if (d <= bestD && hasLineOfSight(p)) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    /** Точка над игроком: hoverHeight над ногами, а если над ним крыша или земля — над поверхностью над ним. */
    public static Vec3 hoverPoint(Level level, Player p, double orbitAngle) {
        double h = VivaConfig.spotterHover();
        BlockPos pos = p.blockPosition();
        double top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
        double y = top > p.getY() + 2 ? top + h : p.getY() + h;
        y = Math.min(y, level.getMaxBuildHeight() - 2);
        // медленный круг радиусом 2 над головой — не висит неподвижной мишенью
        return new Vec3(p.getX() + Math.cos(orbitAngle) * 2, y, p.getZ() + Math.sin(orbitAngle) * 2);
    }

    private void hover(Player p) {
        orbit += 0.05;
        Vec3 goal = hoverPoint(level(), p, orbit);
        Vec3 d = goal.subtract(position());
        double len = d.length();
        double speed = Math.min(VivaConfig.spotterSpeed(), len * 0.25);
        setDeltaMovement(len < 1e-3 ? Vec3.ZERO : d.scale(speed / len));
        getLookControl().setLookAt(p, 30f, 90f);
        float yaw = (float) (Mth.atan2(p.getZ() - getZ(), p.getX() - getX()) * Mth.RAD_TO_DEG) - 90f;
        setYRot(yaw);
        setYBodyRot(yaw);
    }

    /** Машинам рядом с игроком — где он (метка на spotter.markTicks). @return скольким сообщено */
    public int share(ServerLevel server, Player p) {
        return OrionMachine.markAll(server, p.position(), VivaConfig.spotterShare(), p, VivaConfig.spotterMarkTicks(), false);
    }

    /** Красный пунктир наведения от дрона к игроку. */
    private void beam(ServerLevel server, Player p) {
        Vec3 from = position().add(0, getBbHeight() * 0.3, 0), to = p.getEyePosition();
        Vec3 step = to.subtract(from);
        int n = (int) Math.min(24, step.length());
        DustParticleOptions red = new DustParticleOptions(new Vector3f(0.9f, 0.1f, 0.1f), 0.6f);
        for (int i = 1; i < n; i += 2) {
            Vec3 at = from.add(step.scale(i / (double) n));
            server.sendParticles(red, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (watched != null) tag.putUUID("vivacore:watched", watched);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("vivacore:watched")) watched = tag.getUUID("vivacore:watched");
    }
}
