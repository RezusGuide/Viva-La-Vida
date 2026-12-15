package dev.rezus.vivacore.shield;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.army.FlyingMachine;
import dev.rezus.vivacore.stage.ServerStage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Щит: включён, если вал крутится не медленнее {@code shield.minRpm}, сеть не перегружена и стадия сервера дошла до
 * стадии уровня. Нагрузка — {@code shield.<уровень>.stressPerRpm} (Create умножает на скорость).
 * Задача 19, п. 4; номера в «09 Тесты» нет — {@code ShieldGameTests}.
 */
public class ShieldBlockEntity extends KineticBlockEntity {
    /** Почему щит молчит — для очков инженера. */
    public enum Status { ACTIVE, SLOW, OVERSTRESSED, STAGE }

    private Status status = Status.SLOW;
    private int intercepted;

    public ShieldBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ShieldBlockEntity(BlockPos pos, BlockState state) {
        this(ShieldRegistry.BLOCK_ENTITY.get(), pos, state);
    }

    public ShieldTier tier() {
        return getBlockState().getBlock() instanceof ShieldBlock b ? b.tier() : ShieldTier.SMALL;
    }

    public boolean active() {
        return status == Status.ACTIVE;
    }

    public int intercepted() {
        return intercepted;
    }

    @Override
    public float calculateStressApplied() {
        float impact = (float) tier().stressPerRpm();
        this.lastStressApplied = impact;
        return impact;
    }

    /** Правило включения (чистая функция — для теста). */
    public static Status statusFor(float speed, boolean overstressed, int serverStage, int needStage, int minRpm) {
        if (serverStage < needStage) return Status.STAGE;
        if (overstressed) return Status.OVERSTRESSED;
        if (Math.abs(speed) < minRpm) return Status.SLOW;
        return Status.ACTIVE;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) return;
        Status now = statusFor(getSpeed(), isOverStressed(), ServerStage.get(server.getServer()), tier().stage(),
                VivaConfig.shieldMinRpm());
        if (now != status) {
            status = now;
            if (active()) Shields.set(level, worldPosition, tier().radius());
            else Shields.clear(level, worldPosition);
            server.playSound(null, worldPosition, active() ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
                    SoundSource.BLOCKS, 1f, 1f);
            sendData();
        }
        if (!active()) return;
        int radius = tier().radius();
        // радиус мог смениться в конфиге
        Shields.set(level, worldPosition, radius);
        long t = server.getGameTime() + worldPosition.hashCode();
        if (t % VivaConfig.shieldScanInterval() == 0) guard(server, radius);
        int ring = VivaConfig.shieldRingInterval();
        if (ring > 0 && t % ring == 0) ring(server, radius);
    }

    /** Гасит вражеские снаряды и бьёт летающие машины внутри купола. */
    private void guard(ServerLevel server, int radius) {
        Vec3 c = Vec3.atCenterOf(worldPosition);
        double r2 = (double) radius * radius;
        AABB box = new AABB(worldPosition).inflate(radius);
        for (Projectile p : server.getEntitiesOfClass(Projectile.class, box,
                p -> p.position().distanceToSqr(c) <= r2 && Shields.hostileProjectile(p))) {
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY(), p.getZ(), 8, 0.2, 0.2, 0.2, 0.1);
            p.discard();
            intercepted++;
        }
        int interval = VivaConfig.shieldScanInterval();
        float damage = (float) (VivaConfig.shieldFlyerDamage() * interval / 20.0);
        if (damage <= 0) return;
        for (FlyingMachine m : server.getEntitiesOfClass(FlyingMachine.class, box,
                m -> m.isAlive() && m.position().distanceToSqr(c) <= r2)) {
            m.hurt(server.damageSources().lightningBolt(), damage);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.getX(), m.getY() + m.getBbHeight() / 2, m.getZ(),
                    4, 0.4, 0.4, 0.4, 0.05);
        }
    }

    /** Граница купола частицами: экватор и два меридиана. */
    private void ring(ServerLevel server, int radius) {
        Vec3 c = Vec3.atCenterOf(worldPosition);
        int n = Math.max(24, radius * 4);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            double x = Math.cos(a) * radius, z = Math.sin(a) * radius;
            server.sendParticles(ParticleTypes.END_ROD, c.x + x, c.y, c.z + z, 1, 0, 0, 0, 0);
            if (i % 2 == 0) {
                server.sendParticles(ParticleTypes.END_ROD, c.x + x, c.y + Math.abs(z), c.z, 1, 0, 0, 0, 0);
                server.sendParticles(ParticleTypes.END_ROD, c.x, c.y + Math.abs(x), c.z + z, 1, 0, 0, 0, 0);
            }
        }
    }

    @Override
    public void remove() {
        if (level != null) Shields.clear(level, worldPosition);
        super.remove();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putString("vivacore:shield", status.name());
        tag.putInt("vivacore:intercepted", intercepted);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        try {
            status = Status.valueOf(tag.getString("vivacore:shield"));
        } catch (IllegalArgumentException e) {
            status = Status.SLOW;
        }
        intercepted = tag.getInt("vivacore:intercepted");
        // после загрузки чанка сервер пересчитает состояние на первом тике
        if (!clientPacket && level != null && !level.isClientSide()) status = Status.SLOW;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        tooltip.add(Component.literal("    ").append(Component.translatable("vivacore.shield.goggles.title")
                .withStyle(ChatFormatting.GRAY)));
        tooltip.add(Component.literal("     ").append(Component.translatable("vivacore.shield.status." +
                status.name().toLowerCase(java.util.Locale.ROOT), tier().stage(), VivaConfig.shieldMinRpm())
                .withStyle(active() ? ChatFormatting.AQUA : ChatFormatting.RED)));
        tooltip.add(Component.literal("     ").append(Component.translatable("vivacore.shield.goggles.radius", tier().radius())
                .withStyle(ChatFormatting.GRAY)));
        tooltip.add(Component.literal("     ").append(Component.translatable("vivacore.shield.goggles.intercepted", intercepted)
                .withStyle(ChatFormatting.GRAY)));
        return true;
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(tier().radius() + 1);
    }
}
