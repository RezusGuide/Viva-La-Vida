package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.shield.Shields;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * «Ядерный удар» ОРИОНа по координатам игрока (задача 22, п. 3; заметка 18, «Решения Батыра (18.12, 18:51)»).
 * Отсчёт countdownDays (игровые дни, или реальные при realTime) с напоминаниями: каждый день, за минуту и за 10 секунд.
 * На нуле: щиты у цели греются (малый и средний перегреваются и пропускают взрыв, большой держит), через 5 тиков —
 * взрыв силы power. Потом falloutDays дней радиация в radiationRadius: эффект Create Nuclear (createnuclear:radiation —
 * урон и защиту костюмом считает его мод), без него — своё отравление и слабость без полного комплекта из
 * fallbackProtection. Щит радиацию по умолчанию не держит. Отменённая программа ОРИОНа отменяет удар.
 * Номера в «09 Тесты» нет — EventGameTests22.nuke*.
 */
public final class NukeEvent extends EventLogic {
    static final String X = "x", Z = "z", WHO = "who", PHASE = "phase", AT = "at", DEADLINE = "deadline";
    static final int COUNTDOWN = 0, DETONATING = 1, FALLOUT = 2;
    private static final int[] REMIND = {1200, 200};

    static EventManager.Started start(MinecraftServer server, String who, BlockPos target, int days) {
        if (VivaConfig.nukeOrionCancels() && Orion.isProgramCancelled(server)) {
            return EventManager.Started.fail(Component.translatable("vivacore.event.nuke.error.orion"));
        }
        CompoundTag data = new CompoundTag();
        data.putInt(X, target.getX());
        data.putInt(Z, target.getZ());
        data.putString(WHO, who);
        data.putInt(PHASE, COUNTDOWN);
        if (VivaConfig.nukeRealTime()) data.putLong(DEADLINE, System.currentTimeMillis() + days * 86_400_000L);
        return EventManager.start(server, EventKind.NUKE, days * EventText.DAY, data);
    }

    static int phase(ActiveEvent e) {
        return e.data().getInt(PHASE);
    }

    static BlockPos target(ServerLevel level, ActiveEvent e) {
        int x = e.data().getInt(X), z = e.data().getInt(Z);
        level.getChunk(x >> 4, z >> 4); // загрузить, иначе высота неизвестна
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    @Override
    boolean ownTimer() {
        return true;
    }

    @Override
    void tick(MinecraftServer server, ActiveEvent e) {
        if (VivaConfig.nukeOrionCancels() && phase(e) != FALLOUT && Orion.isProgramCancelled(server)) {
            e.data().putBoolean("orion", true);
            EventManager.end(server, e, End.STOPPED);
            return;
        }
        switch (phase(e)) {
            case COUNTDOWN -> countdown(server, e);
            case DETONATING -> {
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
        } else if (!VivaConfig.eventsPauseWhenEmpty() || server.getPlayerCount() > 0) {
            e.setRemaining(before - 1);
        }
        EventData.get(server).setDirty();
        int now = e.remaining();
        boolean remind = now > 0 && now / EventText.DAY != before / EventText.DAY;
        for (int r : REMIND) remind |= before > r && now <= r;
        if (remind) {
            EventManager.broadcast(server, Component.translatable("vivacore.event.nuke.remind", e.data().getInt(X), e.data().getInt(Z),
                    EventText.remaining(now)).withStyle(net.minecraft.ChatFormatting.RED));
        }
        if (now <= 0) arm(server, e);
    }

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
        if (!VivaConfig.eventsPauseWhenEmpty() || server.getPlayerCount() > 0) e.setRemaining(e.remaining() - 1);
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
    void onEnd(MinecraftServer server, ActiveEvent e, End reason) {}

    @Override
    public Component title(ActiveEvent e) {
        return Component.translatable(phase(e) == FALLOUT ? "vivacore.event.nuke.fallout" : "vivacore.event.nuke",
                e.data().getInt(X), e.data().getInt(Z));
    }

    @Override
    String icon(ActiveEvent e) {
        return phase(e) == FALLOUT ? "fallout" : "nuke";
    }

    @Override
    Component startMessage(ActiveEvent e) {
        return Component.translatable("vivacore.event.nuke.start", e.data().getString(WHO), e.data().getInt(X), e.data().getInt(Z),
                EventText.remaining(e.total()));
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        if (e.data().getBoolean("orion")) return Component.translatable("vivacore.event.nuke.end.orion");
        if (phase(e) == FALLOUT) return Component.translatable("vivacore.event.nuke.end.clean");
        return Component.translatable("vivacore.event.nuke.end.stopped");
    }
}
