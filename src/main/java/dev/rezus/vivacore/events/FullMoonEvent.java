package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * «Полнолуние» (задача 22, п. 9): луна полная всё событие ({@link dev.rezus.vivacore.mixin.DimensionTypeMoonMixin} — и ванильная
 * сложность от луны растёт), ночью враждебные мобы верхнего мира сильнее (events.fullmoon.*) и чаще приходят парой.
 * Номера в «09 Тесты» нет — EventGameTests22.fullMoon*.
 */
public final class FullMoonEvent extends EventLogic {
    private static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "full_moon");
    static final String EXTRA = "vivacore:full_moon_extra";

    /** Луна полная: на сервере — пока идёт событие, у клиента — пока есть его плашка. Читает миксин фазы луны. */
    public static volatile boolean forced;

    static boolean night(ServerLevel level) {
        long t = level.getDayTime() % 24000L;
        return t >= 13000 && t < 23000;
    }

    /** Ночной враждебный моб: усилить и, может быть, привести второго. Зовёт {@link EventSpawns}. */
    static void onNightSpawn(ServerLevel level, Mob mob) {
        if (!night(level) || mob.getPersistentData().getBoolean(EXTRA)) {
            if (night(level)) empower(mob);
            return;
        }
        empower(mob);
        if (level.random.nextDouble() >= VivaConfig.fullMoonExtraChance()) return;
        Mob twin = (Mob) mob.getType().create(level);
        if (twin == null) return;
        twin.moveTo(mob.getX() + level.random.nextInt(3) - 1, mob.getY(), mob.getZ() + level.random.nextInt(3) - 1, mob.getYRot(), 0);
        twin.getPersistentData().putBoolean(EXTRA, true);
        twin.finalizeSpawn(level, level.getCurrentDifficultyAt(twin.blockPosition()), MobSpawnType.EVENT, null);
        empower(twin);
        level.addFreshEntityWithPassengers(twin);
    }

    static void empower(Mob mob) {
        multiply(mob, Attributes.MAX_HEALTH, VivaConfig.fullMoonHealth());
        multiply(mob, Attributes.ATTACK_DAMAGE, VivaConfig.fullMoonDamage());
        multiply(mob, Attributes.MOVEMENT_SPEED, VivaConfig.fullMoonSpeed());
        mob.setHealth(mob.getMaxHealth());
    }

    private static void multiply(Mob mob, Holder<Attribute> attribute, double factor) {
        AttributeInstance a = mob.getAttribute(attribute);
        if (a != null) a.addOrReplacePermanentModifier(new AttributeModifier(MODIFIER, factor - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    @Override
    void tick(MinecraftServer server, ActiveEvent e) {
        forced = true;
    }

    @Override
    void onEnd(MinecraftServer server, ActiveEvent e, End reason) {
        forced = false;
    }

    @Override
    public Component title(ActiveEvent e) {
        return Component.translatable("vivacore.event.fullmoon");
    }

    @Override
    Component startMessage(ActiveEvent e) {
        return Component.translatable("vivacore.event.fullmoon.start", EventText.daysText(EventText.days(e.total())));
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        return Component.translatable("vivacore.event.fullmoon.end");
    }
}
