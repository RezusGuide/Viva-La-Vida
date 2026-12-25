package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.compat.BoryaBridge;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Коты деревни бессмертны (проверка Батыра 21.12, п. 8): староста и жители (метка {@link #RESIDENT}, ставит оператор
 * {@code /viva admin village resident}). Урон не проходит, но копится; набралось village.villageCatHurt — кот исчезает
 * облачком и появляется у своего дома (староста — на своём месте) целым. Прямой удар игрока снижает его репутацию;
 * мобы, огонь, падение — без штрафа. Удар по любому другому коту в деревне — штраф поменьше. /kill работает как обычно.
 */
public final class VillageCats {
    private VillageCats() {}

    public static final String RESIDENT = "vivacore_resident";
    private static final String HURT = "vivacore_hurt", HOME = "vivacore_home";

    static void register(IEventBus bus) {
        bus.addListener(VillageCats::onDamage);
        bus.addListener((EntityJoinLevelEvent e) -> {
            // староста до 21.12 был неуязвим: теперь урон считаем сами, иначе удар не дойдёт до события
            if (!e.getLevel().isClientSide() && Elder.isElder(e.getEntity())) {
                e.getEntity().setInvulnerable(false);
                e.getEntity().setCustomNameVisible(true); // имя «Староста» над головой и у старого старосты
            }
        });
    }

    public static boolean isVillageCat(@Nullable Entity e) {
        return Elder.isElder(e) || e instanceof Cat && e.getTags().contains(RESIDENT);
    }

    /** Отметить кота жителем: дом — где он сейчас. */
    static void resident(Cat cat) {
        resident(cat, cat.blockPosition());
    }

    /** То же с заданным домом: жители {@code village.npc} (дом — у своей кровати). */
    public static void resident(Cat cat, BlockPos home) {
        cat.addTag(RESIDENT);
        cat.setPersistenceRequired();
        cat.getPersistentData().putLong(HOME, home.asLong());
    }

    @Nullable
    static BlockPos home(Entity cat) {
        if (Elder.isElder(cat) && cat.getServer() != null) return VillageData.get(cat.getServer()).elderHome;
        return cat.getPersistentData().contains(HOME) ? BlockPos.of(cat.getPersistentData().getLong(HOME)) : null;
    }

    @Nullable
    static ServerPlayer attacker(DamageSource s) {
        return s.getEntity() instanceof ServerPlayer p ? p : null;
    }

    static void onDamage(LivingIncomingDamageEvent e) {
        LivingEntity cat = e.getEntity();
        if (cat.level().isClientSide()) return;
        DamageSource s = e.getSource();
        ServerPlayer p = attacker(s);
        if (isVillageCat(cat)) {
            if (s.is(DamageTypes.GENERIC_KILL)) return; // оператор убирает командой
            e.setCanceled(true);
            if (p != null && !Reputation.ignored(p)) Reputation.add(p, -VivaConfig.REPUTATION_HIT_VILLAGE_CAT.get(), "удар по коту деревни");
            hurt(cat, s, e.getAmount());
            return;
        }
        if (p != null && !Reputation.ignored(p) && (cat instanceof Cat || BoryaBridge.isCat(cat)) && !own(p, cat)
                && Reputation.zone(cat.level(), cat.blockPosition())) {
            Reputation.add(p, -VivaConfig.REPUTATION_HIT_CAT.get(), "удар по коту в деревне");
        }
    }

    private static boolean own(ServerPlayer p, LivingEntity cat) {
        return cat instanceof net.minecraft.world.entity.TamableAnimal t && p.getUUID().equals(t.getOwnerUUID());
    }

    /** Урон кота деревни: копим; набралось — домой. Пустота — сразу домой. */
    static void hurt(LivingEntity cat, DamageSource s, float amount) {
        ServerLevel level = (ServerLevel) cat.level();
        level.broadcastDamageEvent(cat, s);
        float total = cat.getPersistentData().getFloat(HURT) + amount;
        if (total < VivaConfig.VILLAGE_CAT_HURT.get() && !s.is(DamageTypes.FELL_OUT_OF_WORLD) && !s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            cat.getPersistentData().putFloat(HURT, total);
            return;
        }
        goHome(cat);
    }

    static void goHome(LivingEntity cat) {
        ServerLevel level = (ServerLevel) cat.level();
        if (cat instanceof dev.rezus.vivacore.village.npc.Resident r) r.sentHome(); // до утра не выйдет
        level.sendParticles(ParticleTypes.POOF, cat.getX(), cat.getY() + 0.4, cat.getZ(), 20, 0.3, 0.3, 0.3, 0.02);
        level.playSound(null, cat.blockPosition(), SoundEvents.CAT_HISS, SoundSource.NEUTRAL, 0.8f, 1.0f);
        cat.getPersistentData().remove(HURT);
        cat.setHealth(cat.getMaxHealth());
        cat.clearFire();
        cat.setDeltaMovement(Vec3.ZERO);
        cat.fallDistance = 0;
        BlockPos home = clear(level, home(cat));
        if (home != null && level.dimension() == Level.OVERWORLD) {
            cat.teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            level.sendParticles(ParticleTypes.POOF, cat.getX(), cat.getY() + 0.4, cat.getZ(), 20, 0.3, 0.3, 0.3, 0.02);
        }
    }

    /** На месте кота поставили блок: в нём он бы задыхался и возвращался туда же без конца. Ближайшее свободное место рядом. */
    @Nullable
    static BlockPos clear(ServerLevel level, @Nullable BlockPos home) {
        if (home == null || !stuck(level, home)) return home;
        for (BlockPos at : BlockPos.withinManhattan(home, 4, 4, 4))
            if (!stuck(level, at) && level.getBlockState(at).getFluidState().isEmpty() && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP)) return at.immutable();
        return home;
    }

    private static boolean stuck(ServerLevel level, BlockPos at) {
        return level.getBlockState(at).isSuffocating(level, at) || level.getBlockState(at.above()).isSuffocating(level, at.above());
    }

    static float hurtSoFar(Entity cat) {
        return cat.getPersistentData().getFloat(HURT);
    }
}
