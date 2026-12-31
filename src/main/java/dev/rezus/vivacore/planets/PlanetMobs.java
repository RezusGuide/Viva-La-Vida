package dev.rezus.vivacore.planets;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.Factions;
import dev.rezus.vivacore.orion.Early;
import dev.rezus.vivacore.zones.Nexus;
import dev.rezus.vivacore.planets.PlanetData.State;
import dev.rezus.vivacore.shield.Shields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Заражённые на планете: ставим сами, а не ждём ванильного спавна — у лунных биомов своих мобов Spore нет, и темноты в скафандре
 * не дождаться. Состав и число — от заражения ({@link Planet}): чище планета — мобов меньше, но они крупнее. Бедствия — по
 * одному на пороге.
 */
final class PlanetMobs {
    private PlanetMobs() {}

    static final String TAG = "vivacore_planet";
    static final String CALAMITY = "vivacore_planet_calamity";
    private static final ResourceLocation STRENGTH = ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "planet_strength");
    /** Дальше этого от всех игроков мобы исчезают; ближе — считаются «его» мобами. */
    private static final double FAR = 128, NEAR = 96;

    /** Бедствие планеты: сначала предупреждение, потом оно само. */
    private static final class Calamity {
        final int at;
        int seconds = VivaConfig.planetsCalamityWarning();
        @Nullable
        UUID who;
        /** Сколько секунд оно далеко от игроков. */
        int lost;

        Calamity(int at) {
            this.at = at;
        }
    }

    private static final Map<String, Integer> COUNT = new HashMap<>();
    private static final Map<String, Calamity> CALAMITIES = new HashMap<>();

    static void reset() {
        COUNT.clear();
        CALAMITIES.clear();
    }

    static boolean full(Planet planet) {
        return COUNT.getOrDefault(planet.id(), 0) >= planet.mobsMax();
    }

    /** Планета чистая: заражённые, охрана и очаги исчезают сразу. Именные остаются, если это не наши: Spore сам даёт защитнику имя. */
    static void clean(@Nullable ServerLevel level, Planet planet) {
        CALAMITIES.remove(planet.id());
        if (level != null) sweep(level);
    }

    /** Чистая планета, раз в секунду: заражённых на ней нет, откуда бы они ни взялись. */
    static void sweep(ServerLevel level) {
        List<Entity> ours = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            // умирающий последним ещё должен оставить добычу
            if (e instanceof Mob m && m.isAlive() && (e.getTags().contains(TAG) || e.getTags().contains(Hearths.TAG) || Factions.isSporeMob(e) && !e.hasCustomName())) ours.add(e);
        }
        ours.forEach(Entity::discard);
    }

    /** Прото-разум на планете бывает только её Бедствием (Венера); всех прочих не пускаем. */
    static boolean last(Planet planet, java.util.Set<String> tags) {
        return tags.contains(CALAMITY) && planet.calamities().containsValue(Early.PROTO.toString());
    }

    /** Рядом с раненым Прото-разумом его защитников — не больше, чем было у Нексуса: иначе он зовёт без предела. */
    static boolean crowded(ServerLevel level, Planet planet, Entity e) {
        Calamity c = CALAMITIES.get(planet.id());
        return c != null && c.who != null && e instanceof Mob && level.getEntity(c.who) instanceof Mob m && Early.isProto(m) && Nexus.near(m, e)
                && m.getLastHurtByMobTimestamp() > 0 && m.tickCount - m.getLastHurtByMobTimestamp() < 600 && Nexus.crowded(level, m, level.getGameTime());
    }

    /** Все улетели или погибли: Бедствие ждёт следующего прилёта. */
    static void empty(ServerLevel level, Planet planet) {
        COUNT.remove(planet.id());
        Calamity c = CALAMITIES.remove(planet.id());
        if (c != null && c.who != null && level.getEntity(c.who) instanceof Entity e) e.discard();
    }

    static void died(Planet planet, State s, Entity e) {
        Calamity c = CALAMITIES.get(planet.id());
        if (c == null || !e.getUUID().equals(c.who)) return;
        s.calamities.remove((Integer) c.at);
        CALAMITIES.remove(planet.id());
    }

    static void second(ServerLevel level, Planet planet, State s, List<ServerPlayer> here) {
        List<Mob> mobs = new ArrayList<>();
        List<Entity> far = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof Mob m) || !m.isAlive() || !(Factions.isSporeMob(e) || e.getTags().contains(TAG)) || e.getTags().contains(Hearths.TAG)) continue;
            Calamity c = CALAMITIES.get(planet.id());
            if (e.getTags().contains(CALAMITY)) {
                // чужое (сохранилось в чанке) или отстало от всех — убрать; порог всё ещё ждёт
                boolean ours = c != null && e.getUUID().equals(c.who);
                if (!ours || nearest(here, e) > FAR * 1.5) {
                    far.add(e);
                    if (ours) CALAMITIES.remove(planet.id());
                }
                continue;
            }
            if (e.getTags().contains(Hearths.GUARD)) continue;
            if (e.getTags().contains(TAG) && nearest(here, e) > FAR) far.add(e); // имя не в счёт: Spore сам называет защитника
            else mobs.add(m);
        }
        far.forEach(Entity::discard);
        COUNT.put(planet.id(), mobs.size());
        double infection = Planets.infection(level.getServer(), planet);
        int limit = planet.mobsPerPlayer(infection);
        for (ServerPlayer p : here) {
            int mine = 0;
            for (Mob m : mobs) if (m.distanceToSqr(p) < NEAR * NEAR) mine++;
            for (int i = 0; i < VivaConfig.planetsSpawnsPerSecond() && mine < limit && !full(planet); i++) {
                BlockPos at = spot(level, s, p.blockPosition(), VivaConfig.planetsSpawnMin(), VivaConfig.planetsSpawnMax(), 6, level.random);
                String id = pick(planet, infection, level.random);
                if (at == null || id == null) continue;
                Mob m = spawn(level, planet, id, at, MobSpawnType.NATURAL, TAG);
                if (m == null) continue;
                mine++;
                COUNT.merge(planet.id(), 1, Integer::sum);
            }
        }
        calamity(level, planet, s, here);
    }

    private static double nearest(List<ServerPlayer> here, Entity e) {
        double best = Double.MAX_VALUE;
        for (ServerPlayer p : here) best = Math.min(best, p.distanceToSqr(e));
        return Math.sqrt(best);
    }

    /** Кого ставить при таком заражении: сначала вес, потом моб этого веса. */
    @Nullable
    static String pick(Planet planet, double infection, RandomSource random) {
        if (planet.pools().isEmpty()) return null;
        List<List<String>> pools = List.copyOf(planet.pools().values());
        int index = 0;
        if (!planet.mix().isEmpty()) {
            int[] row = planet.mix().get(Math.min(planet.mix().size() - 1, Planet.quarter(infection)));
            int total = 0, n = Math.min(row.length, pools.size());
            for (int i = 0; i < n; i++) total += row[i];
            int roll = random.nextInt(Math.max(1, total));
            while (index < n - 1 && roll >= row[index]) roll -= row[index++];
        }
        List<String> pool = pools.get(index);
        return pool.isEmpty() ? null : pool.get(random.nextInt(pool.size()));
    }

    /** Моб в точке; null — такого нет в сборке или не влез. */
    @Nullable
    static Mob spawn(ServerLevel level, Planet planet, String id, BlockPos pos, MobSpawnType reason, String... tags) {
        EntityType<?> type = EntityType.byString(id.trim()).orElse(null);
        if (type == null) return null;
        AABB box = type.getDimensions().makeBoundingBox(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (!level.noCollision(box) || level.containsAnyLiquid(box) || !(type.create(level) instanceof Mob m)) return null;
        m.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), reason, null);
        strengthen(m, planet.strength());
        for (String tag : tags) m.addTag(tag);
        return level.addFreshEntity(m) ? m : null;
    }

    private static void strengthen(LivingEntity m, double by) {
        if (by == 1) return;
        for (var attribute : List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE)) {
            var a = m.getAttribute(attribute);
            if (a != null) a.addOrReplacePermanentModifier(new AttributeModifier(STRENGTH, by - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        m.setHealth(m.getMaxHealth());
    }

    /**
     * Пол на расстоянии min…max от центра: сперва на высоте игрока (базы и пещеры), потом поверхность, если она не дальше 32
     * блоков по высоте. Не там, где есть воздух (дом игроков), не у посадки, не у живой станции и не под щитом.
     */
    @Nullable
    static BlockPos spot(ServerLevel level, State s, BlockPos center, int min, int max, int tries, RandomSource random) {
        for (int i = 0; i < tries; i++) {
            double a = random.nextDouble() * Mth.TWO_PI, r = min + random.nextDouble() * Math.max(0, max - min);
            int x = center.getX() + (int) Math.round(Math.cos(a) * r), z = center.getZ() + (int) Math.round(Math.sin(a) * r);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            BlockPos at = null;
            for (int dy = 0; dy <= 10 && at == null; dy++) {
                if (floor(level, new BlockPos(x, center.getY() + dy, z))) at = new BlockPos(x, center.getY() + dy, z);
                else if (floor(level, new BlockPos(x, center.getY() - dy, z))) at = new BlockPos(x, center.getY() - dy, z);
            }
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (at == null && Math.abs(top - center.getY()) <= 32 && floor(level, new BlockPos(x, top, z))) at = new BlockPos(x, top, z);
            if (at == null || !level.isPositionEntityTicking(at) || Planets.landingSafe(level, at) || Hearths.quiet(s, at)
                    || Shields.covers(level, at) || PlanetAir.has(level, at) && !airEverywhere(level, at)) continue;
            return at;
        }
        return null;
    }

    /** На планете с атмосферой воздух есть везде — тогда он не признак дома. */
    private static boolean airEverywhere(ServerLevel level, BlockPos at) {
        return PlanetAir.has(level, new BlockPos(at.getX(), level.getMaxBuildHeight() - 1, at.getZ()));
    }

    /** Стоять можно: твёрдый пол и два пустых блока над ним. */
    static boolean floor(ServerLevel level, BlockPos p) {
        return level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)
                && level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty()
                && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty();
    }

    // ---------------------------------------------------------------- Бедствия

    /** Под небом и не у свежей посадки. */
    private static List<ServerPlayer> outside(ServerLevel level, List<ServerPlayer> here) {
        return here.stream().filter(p -> level.canSeeSky(p.blockPosition()) && !Planets.landingSafe(level, p.blockPosition())).toList();
    }

    /**
     * Секунда вышедшего Бедствия: потеряло цель — снова идёт к ближайшему игроку, долго не может дойти (застряло, упало в
     * пещеру) — выходит заново в min…max блоках от того, кто под небом. Здоровье прежнее. Числа — геймдизайнер, 31.12.
     *
     * @return сколько секунд подряд оно далеко
     */
    static int chase(ServerLevel level, State s, Mob m, int lost, List<ServerPlayer> here, int min, int max) {
        if (m.getTarget() == null || !m.getTarget().isAlive()) {
            here.stream().filter(p -> p.isAlive() && !p.isCreative() && !p.isSpectator())
                    .min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(m))).ifPresent(m::setTarget);
        }
        List<ServerPlayer> outside = outside(level, here);
        // рядом, но в породе под игроком (Газенбрехер прокопался и застрял) — тоже отстало, если никто никого не ранил
        boolean fights = m.tickCount - m.getLastHurtMobTimestamp() < 20 || m.tickCount - m.getLastHurtByMobTimestamp() < 20;
        if (nearest(here, m) <= VivaConfig.planetsCalamityNear() && (fights || outside.isEmpty() || level.canSeeSky(m.blockPosition()))) return 0;
        if (outside.isEmpty()) return lost; // под землю за ними не ходит
        if (lost + 1 < VivaConfig.planetsCalamityLost()) return lost + 1;
        ServerPlayer p = outside.get(level.random.nextInt(outside.size()));
        BlockPos at = spot(level, s, p.blockPosition(), min, max, 12, level.random);
        if (at == null || !level.canSeeSky(at)) return lost; // места нет — ещё раз через секунду
        AABB box = m.getType().getDimensions().makeBoundingBox(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
        if (!level.noCollision(box) || level.containsAnyLiquid(box)) return lost;
        VivaCore.LOGGER.info("Viva Core: Бедствие не дошло, {} → {}", m.blockPosition().toShortString(), at.toShortString());
        m.getNavigation().stop();
        m.resetFallDistance();
        m.teleportTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
        if (!p.isCreative() && !p.isSpectator()) m.setTarget(p);
        return 0;
    }

    private static void calamity(ServerLevel level, Planet planet, State s, List<ServerPlayer> here) {
        if (s.calamities.isEmpty()) return;
        Calamity c = CALAMITIES.get(planet.id());
        if (c != null && c.who != null) {
            // пропало само (разгрузилось, убрал другой мод) — порог снова ждёт
            if (level.getEntity(c.who) instanceof Mob m) c.lost = chase(level, s, m, c.lost, here, VivaConfig.planetsCalamityBackMin(), VivaConfig.planetsCalamityBackMax());
            else CALAMITIES.remove(planet.id());
            return;
        }
        // под землёй его не поставить: ждём, пока кто-нибудь выйдет под небо
        List<ServerPlayer> outside = outside(level, here);
        if (outside.isEmpty()) return;
        if (c == null) {
            CALAMITIES.put(planet.id(), new Calamity(s.calamities.stream().max(Integer::compare).orElseThrow()));
            for (ServerPlayer p : here) p.sendSystemMessage(Component.translatable("vivacore.planets.calamity.soon"));
            return;
        }
        if (--c.seconds > 0) return;
        String id = planet.calamities().get(c.at);
        if (id == null || EntityType.byString(id).isEmpty()) {
            s.calamities.remove((Integer) c.at); // такого моба в сборке нет
            CALAMITIES.remove(planet.id());
            return;
        }
        ServerPlayer near = outside.get(level.random.nextInt(outside.size()));
        BlockPos at = spot(level, s, near.blockPosition(), VivaConfig.planetsCalamityMin(), VivaConfig.planetsCalamityMax(), 12, level.random);
        if (at == null || !level.canSeeSky(at)) return; // место не нашлось — ещё раз через секунду
        Mob m = spawn(level, planet, id, at.above(), MobSpawnType.EVENT, TAG, CALAMITY, Nexus.QUIET);
        if (m == null) return;
        if (Early.isProto(m)) Nexus.calm(m);
        m.setPersistenceRequired();
        m.setTarget(near);
        c.who = m.getUUID();
        VivaCore.LOGGER.info("Viva Core: {} — Бедствие {} у {}", planet.id(), id, at.toShortString());
        for (ServerPlayer p : here) p.sendSystemMessage(Component.translatable("vivacore.planets.calamity.here", m.getType().getDescription()));
    }
}
