package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.orion.block.OrionBlocks;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

/**
 * Сейсмодатчики ОРИОНа (army.tactics.seismic): пока датчик стоит, машины ОРИОНа в shareRange знают, где игроки под землёй
 * в его радиусе ({@link OrionMachine#mark}). Машина ставит датчик сама, если её цель-игрок ушёл под землю, а другого датчика
 * рядом нет; оператор — /viva test seismic. Позиции хранятся в сохранении мира. Номера в «09 Тесты» нет — SeismicGameTests.
 */
public final class Seismic {
    private Seismic() {}

    /** Позиции датчиков в измерении. */
    public static final class Data extends SavedData {
        private final Set<BlockPos> sensors = new HashSet<>();

        void add(BlockPos pos) {
            if (sensors.add(pos.immutable())) setDirty();
        }

        void remove(BlockPos pos) {
            if (sensors.remove(pos)) setDirty();
        }

        public Set<BlockPos> sensors() {
            return Set.copyOf(sensors);
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (BlockPos p : sensors) list.add(LongTag.valueOf(p.asLong()));
            tag.put("sensors", list);
            return tag;
        }

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            for (Tag t : tag.getList("sensors", Tag.TAG_LONG)) d.sensors.add(BlockPos.of(((LongTag) t).getAsLong()));
            return d;
        }
    }

    public static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load, null), "vivacore_seismic");
    }

    /** Раз в секунду: каждый датчик слушает игроков под землёй и сообщает машинам. */
    public static void tick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            Data d = level.getDataStorage().get(new SavedData.Factory<>(Data::new, Data::load, null), "vivacore_seismic");
            if (d == null || d.sensors.isEmpty()) continue;
            for (BlockPos pos : d.sensors()) {
                if (!level.isLoaded(pos)) continue;
                if (!level.getBlockState(pos).is(OrionBlocks.SEISMIC_SENSOR.get())) {
                    d.remove(pos); // сломан без события (взрыв мода, /setblock)
                    continue;
                }
                listen(level, pos);
            }
        }
    }

    /** Один датчик: игроки под землёй в радиусе → метка машинам. @return сколько игроков услышано */
    public static int listen(ServerLevel level, BlockPos pos) {
        return listen(level, pos, level.players());
    }

    /** То же для заданных игроков (тесты: тестовый игрок не в мире). */
    static int listen(ServerLevel level, BlockPos pos, java.util.Collection<? extends ServerPlayer> players) {
        double r = VivaConfig.seismicRadius();
        int heard = 0;
        for (ServerPlayer p : players) {
            if (dev.rezus.vivacore.builder.Builder.untouchable(p) || !p.isAlive()) continue;
            if (p.distanceToSqr(Vec3.atCenterOf(pos)) > r * r || !Waves.isUnderground(p)) continue;
            OrionMachine.markAll(level, p.position(), VivaConfig.seismicShare(), p, 60, false);
            heard++;
        }
        if (heard > 0 && level.getGameTime() % 40 == 0) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.05);
            level.playSound(null, pos, SoundEvents.SCULK_CLICKING, SoundSource.HOSTILE, 1.2f, 0.6f);
        }
        return heard;
    }

    /** Ближайший датчик не дальше r или null. */
    @Nullable
    public static BlockPos near(ServerLevel level, BlockPos at, double r) {
        BlockPos best = null;
        double bestD = r * r;
        for (BlockPos p : data(level).sensors) {
            double dd = p.distSqr(at);
            if (dd <= bestD) {
                best = p;
                bestD = dd;
            }
        }
        return best;
    }

    /**
     * Поставить датчик у ног машины (или в точке): только в воздух над твёрдым блоком и не в зоне включённого щита
     * (решение Батыра 16.12 — щит не пускает чужие постройки ОРИОНа). В постройке, где игрок ничего не ломает, — тоже нет:
     * датчик просят сломать. @return место или null
     */
    @Nullable
    public static BlockPos place(ServerLevel level, BlockPos at) {
        if (dev.rezus.vivacore.shield.Shields.covers(level, at)) return null;
        List<BlockPos> tries = new ArrayList<>();
        tries.add(at);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (dx != 0 || dz != 0) tries.add(at.offset(dx, 0, dz));
        for (BlockPos p : tries) {
            if (dev.rezus.vivacore.shield.Shields.covers(level, p)) continue;
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos q = p.above(dy);
                if (dev.rezus.vivacore.protection.SiteProtection.blocksPlayer(level, q)) continue;
                if (level.getBlockState(q).canBeReplaced() && level.getFluidState(q).isEmpty()
                        && level.getBlockState(q.below()).isFaceSturdy(level, q.below(), net.minecraft.core.Direction.UP)) {
                    level.setBlockAndUpdate(q, OrionBlocks.SEISMIC_SENSOR.get().defaultBlockState());
                    level.playSound(null, q, SoundEvents.ANVIL_PLACE, SoundSource.HOSTILE, 0.8f, 1.6f);
                    return q;
                }
            }
        }
        return null;
    }

    /** Машина: цель-игрок под землёй, датчика рядом нет — поставить (Tactics.tick, раз в 2 с). */
    static void deployTick(OrionMachine m, ServerLevel level) {
        if (!VivaConfig.seismicDeploy() || m.machine().infected || m.machine().movement != MachineType.Movement.GROUND || m.machine().boss()) return;
        if (!(m.getTarget() instanceof ServerPlayer p) || !Waves.isUnderground(p) || !m.onGround()) return;
        long now = level.getGameTime();
        if (now < m.tactics.seismicReady) return;
        if (near(level, m.blockPosition(), VivaConfig.seismicSpacing()) != null) return;
        if (p.distanceTo(m) > VivaConfig.seismicRadius()) return;
        m.tactics.seismicReady = now + VivaConfig.seismicCooldown();
        BlockPos at = place(level, m.blockPosition());
        if (at != null) p.displayClientMessage(Component.translatable("vivacore.army.seismic"), true);
    }

    public static void onServerStopped() {
    }
}
