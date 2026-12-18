package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.army.Factions;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * «Зомби-апокалипсис»: естественный враждебный спавн верхнего мира — зомби, и солнце их не жжёт
 * ({@link dev.rezus.vivacore.mixin.ZombieMixin}). Зомби ивента помечены в NBT ({@link #TAG}).
 */
public final class ZombieEvent extends EventLogic {
    /** Что делать с зомби ивента, когда он кончился. */
    public enum After { BURN, VANISH, STAY }

    public static final String TAG = "vivacore:event_zombie";

    public static boolean isEventZombie(Entity e) {
        return e instanceof Zombie && e.getPersistentData().getBoolean(TAG);
    }

    /** Солнце не трогает: ивент идёт или зомби решено оставить как есть. */
    public static boolean sunProof(Zombie z) {
        if (!(z.level() instanceof ServerLevel level) || !isEventZombie(z)) return false;
        return VivaConfig.zombieAfter() == After.STAY || EventManager.isActive(level.getServer(), EventKind.ZOMBIE);
    }

    /** Не заменять: список events.zombie.keep. Машины ОРИОНа и Spore отсеивает {@link EventSpawns}. */
    static boolean keeps(Mob mob) {
        for (String rule : VivaConfig.zombieKeep()) if (Factions.matches(rule.trim(), mob)) return true;
        return false;
    }

    /** Зомби вместо mob (в мир ещё не добавлен). Моб в воздухе (фантом) — зомби на поверхности под ним. */
    @Nullable
    static Zombie replacement(ServerLevel level, Mob mob) {
        Zombie z = EntityType.ZOMBIE.create(level);
        if (z == null) return null;
        BlockPos pos = mob.blockPosition();
        double y = mob.getY();
        if (level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()) {
            y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        }
        z.moveTo(mob.getX(), y, mob.getZ(), mob.getYRot(), 0);
        z.getPersistentData().putBoolean(TAG, true);
        z.finalizeSpawn(level, level.getCurrentDifficultyAt(z.blockPosition()), MobSpawnType.EVENT, null);
        arm(z);
        return z;
    }

    /** Зомби ивента ломают двери (events.zombie_apocalypse.breakDoors). Под щитом — нет: щит запрещает мобам ломать блоки. */
    static void arm(Zombie z) {
        if (VivaConfig.zombieBreakDoors()) z.setCanBreakDoors(true); // сам проверит, умеет ли этот вид ломать двери
    }

    /** Лишние зомби растущей волны: extraPerDay за каждый прошедший день ивента. @return сколько добавлено */
    static int extra(ServerLevel level, Mob near, ActiveEvent e) {
        double want = VivaConfig.zombieExtraPerDay() * ((e.total() - e.remaining()) / EventText.DAY);
        int n = (int) want + (level.random.nextDouble() < want - (int) want ? 1 : 0);
        int made = 0;
        for (int i = 0; i < n; i++) {
            Zombie z = replacement(level, near);
            if (z == null) continue;
            z.moveTo(near.getX() + level.random.nextInt(5) - 2, z.getY(), near.getZ() + level.random.nextInt(5) - 2, z.getYRot(), 0);
            if (level.addFreshEntity(z)) made++;
        }
        return made;
    }

    /** Зомби из выгруженного чанка, когда ивент уже кончился: при VANISH его больше нет. */
    static boolean staleOnLoad(MinecraftServer server, Entity e) {
        return VivaConfig.zombieAfter() == After.VANISH && isEventZombie(e) && !EventManager.isActive(server, EventKind.ZOMBIE);
    }

    @Override
    void onEnd(MinecraftServer server, ActiveEvent e, End reason) {
        if (VivaConfig.zombieAfter() != After.VANISH) return;
        for (ServerLevel level : server.getAllLevels()) {
            for (Zombie z : level.getEntities(EntityTypeTest.forClass(Zombie.class), ZombieEvent::isEventZombie)) vanish(level, z);
        }
    }

    static void vanish(ServerLevel level, Entity e) {
        level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY(0.5), e.getZ(), 20, e.getBbWidth() / 2, e.getBbHeight() / 3, e.getBbWidth() / 2, 0.02);
        e.discard();
    }

    @Override
    public Component title(ActiveEvent e) {
        return Component.translatable("vivacore.event.zombie");
    }

    @Override
    Component startMessage(ActiveEvent e) {
        return Component.translatable("vivacore.event.zombie.start", EventText.daysText(EventText.days(e.total())));
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        return Component.translatable("vivacore.event.zombie.end." + VivaConfig.zombieAfter().name().toLowerCase(Locale.ROOT));
    }
}
