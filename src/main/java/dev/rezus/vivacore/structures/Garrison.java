package dev.rezus.vivacore.structures;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.ArmyEntities;
import dev.rezus.vivacore.army.MachineType;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.army.Waves;
import dev.rezus.vivacore.builder.Builder;
import dev.rezus.vivacore.orion.Orion;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Постоянный гарнизон фабрики ОРИОНа (Н3). Состав — конфиг garrison.roster: вертолёты, «Табит», танки, пехота, страж ядра.
 * <p>
 * Список мест хранится в SavedData, сами машины в мир не сохраняются ({@link OrionMachine#shouldBeSaved}): игрок подошёл —
 * живые места встают на посты, ушёл и бой кончился — убираются. Поэтому гарнизон не задваивается после выгрузки чанков,
 * убитые остаются убитыми, а подбитые помнят здоровье. Раз в игровой день чинятся раненые и возвращается garrison.perDay
 * убитых, начиная с первого. Общие лимиты армии (maxMachines, maxHeavyPerGroup) гарнизон не считает и им не подчиняется.
 * Работает на любой стадии и при army.enabled = false; отмена программы ОРИОНа его выключает.
 * <p>
 * Слои: снаружи танки и часть пехоты, вертолёты парами облетают стены, внутри — тяжёлые, у ядра — страж. «Табит» взлетает
 * с крыши через garrison.alarmDelaySeconds после начала боя.
 * <p>
 * По дороге ({@link #road}): ближе garrison.road.droneDistance — одиночный дрон, ближе patrolDistance — патруль.
 * Номера в «09 Тесты» нет — GarrisonGameTests.
 */
public final class Garrison {
    private Garrison() {}

    // ---------------------------------------------------------------- состояние

    public static final class Data extends SavedData {
        static final String ID = "vivacore_garrison";
        private static final SavedData.Factory<Data> FACTORY = new SavedData.Factory<>(Data::new, Data::load, null);
        /** Убитые места в порядке гибели: первый возвращается первым. */
        final List<String> dead = new ArrayList<>();
        /** Здоровье подбитых, ушедших с поля вместе с игроком. */
        final Map<String, Float> health = new HashMap<>();
        /** День последнего восстановления; −1 — ещё не считали. */
        long day = -1;

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
        }

        static Data load(CompoundTag tag, HolderLookup.Provider lookup) {
            Data d = new Data();
            for (Tag t : tag.getList("dead", Tag.TAG_STRING)) d.dead.add(t.getAsString());
            CompoundTag hp = tag.getCompound("health");
            for (String k : hp.getAllKeys()) d.health.put(k, hp.getFloat(k));
            d.day = tag.contains("day") ? tag.getLong("day") : -1;
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
            ListTag list = new ListTag();
            for (String s : dead) list.add(StringTag.valueOf(s));
            tag.put("dead", list);
            CompoundTag hp = new CompoundTag();
            health.forEach(hp::putFloat);
            tag.put("health", hp);
            tag.putLong("day", day);
            return tag;
        }
    }

    /** Пост: место, тип машины; onGround — высоту взять по местности. */
    record Post(String key, MachineType type, BlockPos at, boolean onGround) {}

    /** Вышедшие в мир машины. Не сохраняется: после перезапуска сервера гарнизон встаёт на посты заново. */
    private static final Map<String, OrionMachine> LIVE = new LinkedHashMap<>();
    /** Вернулись в строй, пока игрок рядом: ждут, пока он отойдёт от поста. */
    private static final List<String> FRESH = new ArrayList<>();
    @Nullable
    private static List<Post> posts;
    @Nullable
    private static BoundingBox postsFor;
    private static int emptySeconds;
    private static int alarmSeconds = -1;
    private static int roadSeconds;
    private static final int PER_SECOND = 6;

    public static void reset() {
        LIVE.clear();
        FRESH.clear();
        posts = null;
        postsFor = null;
        emptySeconds = roadSeconds = 0;
        alarmSeconds = -1;
    }

    // ---------------------------------------------------------------- состав и посты

    /** «тип=число» → места по порядку. Кривые строки пропускаются. */
    static List<Map.Entry<String, MachineType>> roster(List<? extends String> rows) {
        List<Map.Entry<String, MachineType>> out = new ArrayList<>();
        for (String row : rows) {
            int eq = row.indexOf('=');
            MachineType t = eq < 0 ? null : MachineType.byId(row.substring(0, eq).trim());
            int n;
            try {
                n = eq < 0 ? 0 : Integer.parseInt(row.substring(eq + 1).trim());
            } catch (NumberFormatException e) {
                n = 0;
            }
            if (t == null || n <= 0) {
                VivaCore.LOGGER.warn("Viva Core: garrison — непонятная строка «{}»", row);
                continue;
            }
            for (int i = 0; i < Math.min(n, 64); i++) out.add(Map.entry(t.id + "#" + i, t));
        }
        return out;
    }

    static List<Post> posts(ServerLevel level) {
        BoundingBox box = Structures.box(level.getServer(), SiteType.LAB);
        if (box == null) return List.of();
        if (posts != null && box.equals(postsFor)) return posts;
        BlockPos core = Structures.position(level.getServer(), SiteType.LAB);
        List<BlockPos> inner = new ArrayList<>();
        BlockPos guardian = markers(level, box, core, inner);
        posts = layout(roster(VivaConfig.garrisonRoster()), box, guardian != null ? guardian : core, inner);
        postsFor = box;
        return posts;
    }

    /** Расставить состав: страж — у ядра, тяжёлые и часть лёгких — на метках внутри, остальные — кольцом снаружи. */
    static List<Post> layout(List<Map.Entry<String, MachineType>> roster, BoundingBox box, BlockPos guardian, List<BlockPos> inner) {
        List<Post> out = new ArrayList<>();
        List<BlockPos> free = new ArrayList<>(inner);
        List<Map.Entry<String, MachineType>> outside = new ArrayList<>();
        BlockPos c = box.getCenter();
        BlockPos roof = new BlockPos(c.getX(), box.maxY() + 6, c.getZ());
        int air = 0;
        for (var e : roster) if (e.getValue().movement == MachineType.Movement.FLYING && !e.getValue().boss()) air++;
        int flying = 0;
        for (var e : roster) {
            MachineType t = e.getValue();
            if (t == MachineType.CORE_GUARDIAN) out.add(new Post(e.getKey(), t, guardian, false));
            else if (t.boss()) out.add(new Post(e.getKey(), t, roof, false));
            else if (t.movement == MachineType.Movement.FLYING) {
                // пары: места 0–1 рядом, следующая пара — с другой стороны стен
                double a = Math.PI * 2 * (flying / 2) / Math.max(1, (air + 1) / 2) + (flying % 2) * 0.35;
                flying++;
                double r = VivaConfig.garrisonHeliRadius();
                out.add(new Post(e.getKey(), t, new BlockPos((int) Math.round(c.getX() + Math.cos(a) * r), box.maxY() + 8,
                        (int) Math.round(c.getZ() + Math.sin(a) * r)), false));
            } else outside.add(e);
        }
        // внутрь — сначала тяжёлая пехота, потом лёгкая
        for (MachineType want : new MachineType[] {MachineType.INFANTRY_HEAVY, MachineType.INFANTRY_LIGHT}) {
            for (var it = outside.iterator(); it.hasNext() && !free.isEmpty(); ) {
                var e = it.next();
                if (e.getValue() != want) continue;
                out.add(new Post(e.getKey(), want, free.remove(0), false));
                it.remove();
            }
        }
        // танки — по углам дальше от стен, пехота — ближе, поровну по кругу
        List<Map.Entry<String, MachineType>> heavy = outside.stream().filter(e -> e.getValue().heavy).toList();
        List<Map.Entry<String, MachineType>> light = outside.stream().filter(e -> !e.getValue().heavy).toList();
        ring(out, heavy, box, VivaConfig.garrisonTankDistance(), Math.PI / 4);
        ring(out, light, box, VivaConfig.garrisonInfantryDistance(), 0.2);
        return List.copyOf(out);
    }

    /** Кольцо-прямоугольник вокруг коробки в gap блоках от неё. */
    private static void ring(List<Post> out, List<Map.Entry<String, MachineType>> list, BoundingBox box, int gap, double from) {
        BlockPos c = box.getCenter();
        double hx = box.getXSpan() / 2.0 + gap, hz = box.getZSpan() / 2.0 + gap;
        for (int i = 0; i < list.size(); i++) {
            double a = from + Math.PI * 2 * i / list.size();
            double cos = Math.cos(a), sin = Math.sin(a);
            double k = Math.min(hx / Math.max(1e-6, Math.abs(cos)), hz / Math.max(1e-6, Math.abs(sin)));
            out.add(new Post(list.get(i).getKey(), list.get(i).getValue(),
                    new BlockPos((int) Math.round(c.getX() + cos * k), box.minY(), (int) Math.round(c.getZ() + sin * k)), true));
        }
    }

    /**
     * Метки охраны шаблона в мире. Поворот стоящей постройки не хранится — подходит тот, при котором метка ядра попадает
     * в записанное ядро. @return метка стража или null (постройка не из шаблона — тест)
     */
    @Nullable
    private static BlockPos markers(ServerLevel level, BoundingBox box, @Nullable BlockPos core, List<BlockPos> guards) {
        StructureTemplate template = level.getStructureManager().get(SiteType.LAB.template()).orElse(null);
        if (template == null || core == null) return null;
        for (Rotation r : Rotation.values()) {
            StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(r);
            BoundingBox zero = template.getBoundingBox(settings, BlockPos.ZERO);
            if (zero.getXSpan() != box.getXSpan() || zero.getZSpan() != box.getZSpan() || zero.getYSpan() != box.getYSpan()) continue;
            BlockPos origin = new BlockPos(box.minX() - zero.minX(), box.minY() - zero.minY(), box.minZ() - zero.minZ());
            BlockPos guardian = null;
            boolean match = false;
            List<BlockPos> found = new ArrayList<>();
            for (var info : template.filterBlocks(origin, settings, Blocks.STRUCTURE_BLOCK)) {
                String m = Structures.marker(info);
                if (Structures.M_CORE.equals(m)) match = info.pos().equals(core);
                if (Structures.M_GUARDIAN.equals(m)) guardian = info.pos();
                if (Structures.M_GUARD.equals(m)) found.add(info.pos());
            }
            if (!match) continue;
            guards.addAll(found);
            return guardian;
        }
        return null;
    }

    // ---------------------------------------------------------------- ход

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 11 || server instanceof GameTestServer) return;
        List<ServerPlayer> players = server.overworld().players().stream().filter(p -> !p.isSpectator() && p.isAlive() && !Builder.is(p)).toList();
        step(server.overworld(), players, server.overworld().getDayTime() / 24000L);
        road(server.overworld(), players);
    }

    /** Раз в секунду. */
    static void step(ServerLevel level, Collection<ServerPlayer> players, long day) {
        MinecraftServer server = level.getServer();
        if (!VivaConfig.garrisonEnabled() || !Structures.isPlaced(server, SiteType.LAB) || Orion.isProgramCancelled(server)) return;
        BoundingBox box = Structures.box(server, SiteType.LAB);
        if (box == null) return;
        Data d = Data.get(server);
        repair(d, day);
        // вышедшие: записать здоровье; выгруженные вместе с чанком — снова «на базе»
        boolean fight = false;
        for (var it = LIVE.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            OrionMachine m = e.getValue();
            if (m.isRemoved() || !m.isAlive()) {
                it.remove();
                continue;
            }
            if (m.getHealth() < m.getMaxHealth()) d.health.put(e.getKey(), m.getHealth());
            else d.health.remove(e.getKey());
            // цель, ушедшая далеко, боем не считается: в невидимых чанках машина помнит её вечно
            if (m.getTarget() instanceof Player p && p.isAlive() && m.distanceTo(p) < 128) fight = true;
        }
        if (!LIVE.isEmpty()) d.setDirty();
        double near = Double.MAX_VALUE;
        for (ServerPlayer p : players) near = Math.min(near, distance(box, p.getX(), p.getZ()));
        if (near > VivaConfig.garrisonReleaseRange() && !fight) {
            if (!LIVE.isEmpty() && ++emptySeconds >= VivaConfig.garrisonReleaseSeconds()) release();
            return;
        }
        emptySeconds = 0;
        if (near > VivaConfig.garrisonActivateRange()) return;
        alarm(level, players, box, fight);
        int left = PER_SECOND;
        for (Post post : posts(level)) {
            if (left == 0) break;
            if (d.dead.contains(post.key()) || LIVE.containsKey(post.key())) continue;
            if (post.type() == MachineType.GUNSHIP && alarmSeconds < VivaConfig.garrisonAlarmDelay()) continue;
            if (FRESH.contains(post.key()) && players.stream().anyMatch(p -> p.blockPosition().closerThan(post.at(), 48))) continue;
            if (!level.isPositionEntityTicking(post.at())) continue;
            if (spawn(level, post, d)) left--;
        }
    }

    /** Новый день: раненые чинятся, возвращается perDay убитых за каждый прошедший день. */
    static void repair(Data d, long day) {
        if (d.day == day) return;
        long passed = d.day < 0 ? 0 : day - d.day;
        d.day = day;
        d.setDirty();
        if (passed <= 0) return; // первый запуск или часы мира перевели назад
        d.health.keySet().removeIf(k -> !LIVE.containsKey(k));
        for (long n = passed * VivaConfig.garrisonPerDay(); n > 0 && !d.dead.isEmpty(); n--) FRESH.add(d.dead.remove(0));
    }

    /** Бой начался — через alarmDelay взлетает «Табит». */
    private static void alarm(ServerLevel level, Collection<ServerPlayer> players, BoundingBox box, boolean fight) {
        if (alarmSeconds < 0 && !fight) return;
        if (++alarmSeconds != VivaConfig.garrisonAlarmDelay()) return;
        Data d = Data.get(level.getServer());
        if (posts(level).stream().noneMatch(p -> p.type() == MachineType.GUNSHIP && !d.dead.contains(p.key()))) return;
        BlockPos c = box.getCenter();
        level.playSound(null, c, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 64f, 0.7f);
        for (ServerPlayer p : players) {
            if (distance(box, p.getX(), p.getZ()) <= VivaConfig.garrisonActivateRange()) {
                p.displayClientMessage(Component.translatable("vivacore.garrison.alarm"), true);
            }
        }
    }

    private static boolean spawn(ServerLevel level, Post post, Data d) {
        OrionMachine m = ArmyEntities.type(post.type()).create(level);
        if (m == null) return false;
        BlockPos at = post.at();
        if (post.onGround()) at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
        BlockPos c = postsFor == null ? at : postsFor.getCenter();
        float yaw = (float) Math.toDegrees(Math.atan2(at.getZ() - c.getZ(), at.getX() - c.getX())) - 90f; // лицом от стен
        m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0f);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
        m.garrison(post.key());
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
        m.leaveBlocks(level);
        if (m.isAirPatrol() && postsFor != null) m.setHome(new BlockPos(c.getX(), at.getY(), c.getZ())); // облетают фабрику, а не свой пост
        Float hp = d.health.get(post.key());
        if (hp != null) m.setHealth(Math.max(1f, Math.min(hp, m.getMaxHealth())));
        if (!level.addFreshEntity(m)) return false;
        LIVE.put(post.key(), m);
        FRESH.remove(post.key());
        return true;
    }

    /** Все ушли, боя нет: машины — на базу. */
    static void release() {
        LIVE.values().forEach(OrionMachine::discard);
        LIVE.clear();
        FRESH.clear();
        emptySeconds = 0;
        alarmSeconds = -1;
    }

    /** Машина гарнизона погибла — место пустует, пока не дойдёт очередь на восстановление. */
    public static void killed(OrionMachine m) {
        String key = m.garrison();
        if (key == null || LIVE.get(key) != m || m.isShutDown() || m.getServer() == null) return;
        LIVE.remove(key);
        Data d = Data.get(m.getServer());
        d.health.remove(key);
        if (!d.dead.contains(key)) d.dead.add(key);
        d.setDirty();
    }

    /** Расстояние по горизонтали до стен. */
    private static double distance(BoundingBox box, double x, double z) {
        double dx = Math.max(0, Math.max(box.minX() - x, x - box.maxX())), dz = Math.max(0, Math.max(box.minZ() - z, z - box.maxZ()));
        return Math.sqrt(dx * dx + dz * dz);
    }

    // ---------------------------------------------------------------- дорога

    /** Раз в road.intervalSeconds у каждого игрока в пути — дрон или патруль, если рядом ещё нет машин. */
    private static void road(ServerLevel level, Collection<ServerPlayer> players) {
        MinecraftServer server = level.getServer();
        if (!VivaConfig.garrisonRoad() || Orion.isProgramCancelled(server) || ++roadSeconds < VivaConfig.garrisonRoadInterval()) return;
        roadSeconds = 0;
        BlockPos lab = Structures.position(server, SiteType.LAB);
        if (lab == null || level.dimension() != Level.OVERWORLD) return;
        for (ServerPlayer p : players) {
            if (p.isCreative() || level.random.nextDouble() >= VivaConfig.garrisonRoadChance()) continue;
            double dx = p.getX() - lab.getX(), dz = p.getZ() - lab.getZ();
            for (MachineType t : roadGroup(Math.sqrt(dx * dx + dz * dz), level.random)) {
                if (!level.getEntitiesOfClass(OrionMachine.class, new AABB(p.blockPosition()).inflate(96),
                        m -> m.isAlive() && !m.machine().infected && m.tickCount > 40).isEmpty()) break;
                OrionMachine m = Waves.spawnNear(p, t);
                if (m != null) m.mark((LivingEntity) p, 200);
            }
        }
    }

    /** Кто встречается на таком расстоянии от лаборатории. У самых стен — никто: там гарнизон. */
    static List<MachineType> roadGroup(double distance, RandomSource random) {
        if (distance > VivaConfig.garrisonDroneDistance() || distance < VivaConfig.garrisonReleaseRange() * 2) return List.of();
        List<? extends String> rows = distance > VivaConfig.garrisonPatrolDistance() ? VivaConfig.garrisonRoadDrones() : VivaConfig.garrisonRoadPatrol();
        return roster(rows).stream().map(Map.Entry::getValue).toList();
    }

    // ---------------------------------------------------------------- для команды и тестов

    public static Component status(MinecraftServer server) {
        Data d = Data.get(server);
        return Component.translatable("vivacore.garrison.status", LIVE.size(), roster(VivaConfig.garrisonRoster()).size() - d.dead.size(), d.dead.size(),
                String.join(", ", d.dead));
    }

    /** Оператор: вернуть всех. */
    public static void restoreAll(MinecraftServer server) {
        Data d = Data.get(server);
        d.dead.clear();
        d.health.clear();
        d.setDirty();
    }

    public static Map<String, OrionMachine> live() {
        return LIVE;
    }

    /** Машина стоит, пока за ней не придут: для лимитов армии она не считается. */
    public static boolean is(LivingEntity e) {
        return e instanceof OrionMachine m && m.garrison() != null;
    }
}
