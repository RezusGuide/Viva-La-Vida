package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.shield.Shields;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * «Метеориты с пришельцами» (задача 22, п. 8; Clanging Howl под NeoForge 1.21.1 нет — своё). Раз в intervalSeconds
 * с шансом chance у каждого игрока на поверхности в minDistance…maxDistance падает метеорит: 3 секунды огненный след
 * с неба, потом взрыв силы power (кратер), в нём сердце из блоков по стадии (ores) и пришельцы (alienTypes — по
 * умолчанию заражённые машины: «заражение из космоса»). Над зоной щита метеорит сгорает о щит: нагрев, без кратера.
 * Номера в «09 Тесты» нет — EventGameTests22.meteor*.
 */
public final class MeteorEvent extends EventLogic {
    static final String FALLING = "falling";
    static final int FALL_TICKS = 60, HEIGHT = 90;

    @Override
    void tick(MinecraftServer server, ActiveEvent e) {
        ServerLevel level = server.overworld();
        int every = VivaConfig.meteorInterval() * 20;
        if ((e.total() - e.remaining()) % every == every / 2) {
            for (ServerPlayer p : EventWorld.survivors(server)) {
                if (level.random.nextDouble() < VivaConfig.meteorChance()) launch(e, level, p);
            }
        }
        ListTag falling = e.data().getList(FALLING, Tag.TAG_COMPOUND);
        long now = level.getGameTime();
        for (int i = falling.size() - 1; i >= 0; i--) {
            CompoundTag m = falling.getCompound(i);
            BlockPos at = BlockPos.of(m.getLong("pos"));
            long hit = m.getLong("at");
            if (now >= hit) {
                falling.remove(i);
                impact(level, at);
                EventData.get(server).setDirty();
            } else {
                trail(level, at, (hit - now) / (double) FALL_TICKS);
            }
        }
    }

    /** Новый метеорит у игрока. @return место падения или null */
    @Nullable
    static BlockPos launch(ActiveEvent e, ServerLevel level, ServerPlayer p) {
        BlockPos at = null;
        for (int i = 0; i < 12 && at == null; i++) { // не в деревню: сердце метеорита ставит блоки мимо её защиты (docs/event-bench.md)
            BlockPos to = EventWorld.surfaceNear(level, p.blockPosition(), VivaConfig.meteorMinDistance(), VivaConfig.meteorMaxDistance(), level.random);
            if (to != null && !nearVillage(level, to)) at = to;
        }
        if (at == null) return null;
        CompoundTag m = new CompoundTag();
        m.putLong("pos", at.asLong());
        m.putLong("at", level.getGameTime() + FALL_TICKS);
        ListTag list = e.data().getList(FALLING, Tag.TAG_COMPOUND);
        list.add(m);
        e.data().put(FALLING, list);
        for (ServerPlayer near : level.players()) {
            if (near.distanceToSqr(Vec3.atCenterOf(at)) < 160 * 160) {
                near.playNotifySound(SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 2f, 0.5f);
                near.displayClientMessage(Component.translatable("vivacore.event.meteor.incoming"), true);
            }
        }
        return at;
    }

    static boolean nearVillage(ServerLevel level, BlockPos at) {
        for (int dx = -8; dx <= 8; dx += 8) for (int dz = -8; dz <= 8; dz += 8) for (int dy = -2; dy <= 2; dy += 2) {
            if (dev.rezus.vivacore.village.Village.protects(level.getServer(), at.offset(dx, dy, dz))) return true;
        }
        return false;
    }

    /** Огненный след: точка падает с высоты HEIGHT наискось. left — доля пути, что ещё осталась (1 → 0). */
    private static void trail(ServerLevel level, BlockPos at, double left) {
        double x = at.getX() + 0.5 + left * 40, y = at.getY() + left * HEIGHT, z = at.getZ() + 0.5 + left * 25;
        level.sendParticles(ParticleTypes.FLAME, x, y, z, 12, 0.6, 0.6, 0.6, 0.02);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 6, 0.8, 0.8, 0.8, 0.01);
        level.sendParticles(ParticleTypes.LAVA, x, y, z, 2, 0.3, 0.3, 0.3, 0);
    }

    /** Удар. @return true — кратер с сердцем и пришельцами; false — сгорел о щит */
    static boolean impact(ServerLevel level, BlockPos at) {
        if (Shields.covers(level, at)) {
            level.sendParticles(ParticleTypes.EXPLOSION, at.getX() + 0.5, at.getY() + 30, at.getZ() + 0.5, 8, 2, 2, 2, 0);
            Shields.heatNear(level, Vec3.atCenterOf(at), 0, VivaConfig.meteorPower() * 10);
            return false;
        }
        level.explode(null, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, (float) VivaConfig.meteorPower(), true, Level.ExplosionInteraction.TNT);
        List<Block> core = core(ServerStage.get(level.getServer()));
        BlockPos base = at.below(2);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy <= 1; dy++) {
            if (dy == 1 && (dx != 0 || dz != 0) || core.isEmpty()) continue;
            BlockState s = core.get(level.random.nextInt(core.size())).defaultBlockState();
            level.setBlockAndUpdate(base.offset(dx, dy, dz), s);
        }
        ServerPlayer nearest = (ServerPlayer) level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), 128, false);
        List<? extends String> aliens = VivaConfig.meteorAlienTypes();
        for (int i = 0; i < VivaConfig.meteorAliens() && !aliens.isEmpty(); i++) {
            EventSpawner.machine(level, aliens.get(level.random.nextInt(aliens.size())), at.above(), nearest);
        }
        return true;
    }

    /** Блоки сердца по стадии: строка самой высокой стадии ≤ stage. */
    static List<Block> core(int stage) {
        String best = null;
        int bestStage = 0;
        for (String line : VivaConfig.meteorOres()) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            int s;
            try {
                s = Integer.parseInt(line.substring(0, eq).trim());
            } catch (NumberFormatException ex) {
                continue;
            }
            if (s <= stage && s >= bestStage) {
                bestStage = s;
                best = line.substring(eq + 1);
            }
        }
        List<Block> out = new ArrayList<>();
        if (best == null) return out;
        for (String id : best.split("\\|")) {
            ResourceLocation rl = ResourceLocation.tryParse(id.trim());
            if (rl != null && BuiltInRegistries.BLOCK.containsKey(rl)) out.add(BuiltInRegistries.BLOCK.get(rl));
        }
        if (out.isEmpty()) out.add(Blocks.MAGMA_BLOCK);
        return out;
    }

    @Override
    public Component title(ActiveEvent e) {
        return Component.translatable("vivacore.event.meteor");
    }

    @Override
    Component startMessage(ActiveEvent e) {
        return Component.translatable("vivacore.event.meteor.start", EventText.daysText(EventText.days(e.total())));
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        return Component.translatable("vivacore.event.meteor.end");
    }
}
