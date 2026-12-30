package dev.rezus.vivacore.village.npc;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.context.CommandContext;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.village.Elder;
import dev.rezus.vivacore.village.Marks;
import dev.rezus.vivacore.village.Reputation;
import dev.rezus.vivacore.village.Village;
import dev.rezus.vivacore.village.VillageCats;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Население деревни: кто заселён, чья кровать, тревога и бег времени. Кровать жителя — светло-серая, внутри деревни. Появилась
 * свободная — заселяется следующий по файлам; староста получает ближнюю к своему месту. Деревня не загружена — не делается ничего.
 */
public final class Population {
    private Population() {}

    static Spots spots = new Spots();
    static Routes routes = new Routes();
    private static final Map<String, Integer> MISSING = new HashMap<>();
    private static final long NEVER = Long.MIN_VALUE;
    private static long lastDay = NEVER, calmAt = NEVER, alarmUntil = NEVER;
    private static boolean rushing;
    /** Замер: время тика всех жителей, нс, и скользящее среднее, мс на тик. */
    private static long spent;
    private static double load;

    public static void register(ModContainer mod, IEventBus bus) {
        mod.registerConfig(ModConfig.Type.SERVER, ResidentConfig.SPEC, "vivacore-village-server.toml");
        bus.addListener(Population::onTick);
        bus.addListener(Population::onJoin);
        bus.addListener(EventPriority.HIGHEST, Population::onDamage);
        // староста отвечает сам (Elder отменяет событие) — здесь только остановить его; угостили рыбой — тоже постоит
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.EntityInteract e) -> {
            if (!e.getLevel().isClientSide() && e.getTarget() instanceof Resident r && Elder.isElder(r)) r.life().talk(e.getEntity());
        });
        bus.addListener(Population::onCommands);
        bus.addListener((ServerStoppedEvent e) -> reset());
        // Р7: дом перестроили — пересчитать объём и забыть клетки дорог
        bus.addListener((net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e) -> {
            if (e.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) PlayerHomes.changed(level, e.getPos());
        });
        bus.addListener((net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent e) -> {
            if (e.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) PlayerHomes.changed(level, e.getPos());
        });
        // табличку ставят пустой, текст приходит позже: через 5 секунд забыть клетки — «Не входить» вступит в силу; сменили текст — так же
        bus.addListener((net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent e) -> {
            if (e.getPlacedBlock().getBlock() instanceof net.minecraft.world.level.block.SignBlock && e.getLevel() instanceof ServerLevel level) signs = level.getGameTime() + 100;
        });
        bus.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (e.getLevel() instanceof ServerLevel level && level.getBlockState(e.getPos()).getBlock() instanceof net.minecraft.world.level.block.SignBlock) signs = level.getGameTime() + 100;
        });
        // житель тяжелее кошки: прыгнув на грядку, вытоптал бы её
        bus.addListener((net.neoforged.neoforge.event.level.BlockEvent.FarmlandTrampleEvent e) -> {
            if (e.getEntity() instanceof Resident) e.setCanceled(true);
        });
        // Р3: лица на доске заказов — по авторам; при входе и после /reload
        bus.addListener((net.neoforged.neoforge.event.OnDatapackSyncEvent e) -> {
            var authors = Talks.authors();
            e.getRelevantPlayers().forEach(p -> dev.rezus.vivacore.village.VillageNetwork.authors(p, authors));
        });
        Theft.register(bus);
        Smith.register(bus);
        Lodging.register();
        dev.rezus.vivacore.village.Builds.register(mod.getEventBus(), bus);
    }

    /** Кровати жителей (для «Нового снега»: двери рядом с ними держим от сугробов). */
    public static List<BlockPos> beds(net.minecraft.server.MinecraftServer server) {
        List<BlockPos> out = new java.util.ArrayList<>();
        for (ResidentData.Entry e : ResidentData.get(server).all.values()) if (e.bed != null) out.add(e.bed);
        return out;
    }

    /** Р1: участок стройки задевает кровать жителя ("bed") или дом игрока ("home"); null — ничего. Только читает. */
    @Nullable
    public static String occupied(ServerLevel level, net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        ResidentData d = ResidentData.get(level.getServer());
        for (ResidentData.Entry e : d.all.values()) if (e.bed != null && box.isInside(e.bed)) return "bed";
        for (PlayerHomes.Home h : PlayerHomes.homes(level.getServer()).walled().stream().map(HomeData.Home::walls).toList()) {
            for (long c : h.cells) if (box.isInside(BlockPos.getX(c), BlockPos.getY(c), BlockPos.getZ(c))) return "home";
        }
        return null;
    }

    /** Блоки сменились без событий (стройку отменили, старое здание вернули): маршруты и опасное — заново. */
    public static void rebuilt(ServerLevel level) {
        routes.forget();
    }

    /** Праздник: все рады. */
    public static void rejoice(ServerLevel level, BlockPos at) {
        feel(level, at, 128, Emotion.HAPPY, null);
    }

    static void reset() {
        spots = new Spots();
        routes = new Routes();
        visitor = null;
        alwaysVisit = false;
        quiet = false;
        Theft.reset();
        Speech.reset();
        Smith.reset();
        PlayerHomes.LOOKED.clear();
        MISSING.clear();
        lastDay = calmAt = alarmUntil = NEVER;
        rushing = false;
        spent = 0;
        load = 0;
    }

    // ---------------------------------------------------------------- что происходит

    /** Время бежит (игроки спят): новых дел не начинаем. */
    static boolean rushing() {
        return rushing;
    }

    /** Время только что перестало бежать или его сменили командой: житель может сразу оказаться на месте. */
    static boolean justCalmed(ServerLevel level) {
        return calmAt != NEVER && level.getGameTime() - calmAt < 100;
    }

    /** Кто сейчас в гостях: в деревне один визит одновременно. */
    @Nullable
    static String visitor;
    /** Тесты: визит, как только всё сходится, без шанса. */
    static boolean alwaysVisit;
    /** Для тестов: мобы соседних тестов (армия, ивенты) не поднимают тревогу — тест не про неё. */
    static boolean quiet;

    /** Дверь дома игрока житель открывает, только если он внутри этого дома и выходит — или живёт в нём (Р7). */
    static boolean mayOpen(Resident r, BlockPos door) {
        if (!(r.level() instanceof ServerLevel level)) return true;
        PlayerHomes.Home h = PlayerHomes.of(level, door, true);
        return h == null || h.inside(r.blockPosition()) || h.inside(r.blockPosition().above()) || h == lodging(level, r.who());
    }

    /** Чей дом позвать в гости: хозяин в сети и дома, репутация, часы и «не чаще раза в два дня». null — сейчас никого. */
    @Nullable
    static PlayerHomes.Home visitFor(ServerLevel level, Resident r, Schedule.Now now) {
        if (visitor != null && !(find(level, visitor) instanceof Resident v && v.life().visiting())) visitor = null; // гость выгрузился посреди визита
        if (!ResidentConfig.get(ResidentConfig.VISITS) || Elder.isElder(r) || visitor != null || alarm(level)) return null;
        if (now.hour() < ResidentConfig.get(ResidentConfig.VISIT_FROM) || now.hour() >= ResidentConfig.get(ResidentConfig.VISIT_TO)) return null;
        ResidentData data = ResidentData.get(level.getServer());
        long day = level.getDayTime() / 24000;
        List<PlayerHomes.Home> homes = new ArrayList<>(PlayerHomes.homes(level.getServer()).walled().stream().map(HomeData.Home::walls).toList());
        homes.sort(Comparator.comparingLong(h -> h.visitDay));
        for (PlayerHomes.Home h : homes) {
            if (day - h.visitDay < ResidentConfig.get(ResidentConfig.VISIT_DAYS) || h.home.id() == data.entry(r.who()).lodge) continue; // к себе домой в гости не ходят
            // печать ставят и далеко от деревни: туда в гости не ходят
            if (!Village.near(level.getServer(), GlobalPos.of(level.dimension(), h.door), ResidentConfig.get(ResidentConfig.HOME_DISTANCE))) continue;
            UUID host = h.owners().stream().filter(id -> level.getPlayerByUUID(id) instanceof ServerPlayer p && !p.isSpectator() && h.inside(p.blockPosition())
                    && Reputation.get(p) >= ResidentConfig.get(ResidentConfig.VISIT_REPUTATION)).findFirst().orElse(null);
            if (host == null) continue;
            if (!(level.getBlockState(h.door).getBlock() instanceof DoorBlock) || !Spots.floor(level, h.outside)) continue;
            if (!alwaysVisit && level.random.nextDouble() >= ResidentConfig.get(ResidentConfig.VISIT_CHANCE)) return null;
            h.visitDay = day;
            h.host = host;
            HomeData.get(level.getServer()).setDirty();
            visitor = r.who();
            return h;
        }
        return null;
    }

    static boolean alarm(ServerLevel level) {
        return level.getGameTime() < alarmUntil;
    }

    static void spend(long nanos) {
        spent += nanos;
    }

    static double load() {
        return load;
    }

    /** Свой ли это житель: за чужими (тест, команда summon) распорядка нет, они стоят. */
    static boolean owns(Resident r) {
        if (!(r.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return false;
        if (Elder.isElder(r)) return true;
        ResidentData.Entry e = ResidentData.get(level.getServer()).all.get(r.who());
        return e != null && r.getUUID().equals(e.uuid);
    }

    // ---------------------------------------------------------------- тик

    /** Когда забыть клетки после табличек (игровое время); 0 — не надо. */
    private static long signs;

    private static void onTick(ServerTickEvent.Post e) {
        if (signs != 0 && e.getServer().overworld().getGameTime() >= signs) {
            signs = 0;
            routes.forget();
        }
        ServerLevel level = e.getServer().overworld();
        BlockPos point = Village.point(e.getServer());
        if (point == null || !ResidentConfig.get(ResidentConfig.ENABLED) || !level.isPositionEntityTicking(point)) return;
        long from = System.nanoTime();
        spots.tick(level, point);
        int t = e.getServer().getTickCount();
        if (t % 20 == 0) {
            time(level);
            if (!quiet && danger(level, point)) {
                if (!alarm(level)) { // тревога началась: все пугаются, ближний к точке кричит
                    feel(level, point, 128, Emotion.SCARED, null);
                    Speech.one(level, point, 128, "feel.alarm");
                }
                alarmUntil = level.getGameTime() + 20 + ResidentConfig.get(ResidentConfig.ALARM_SECONDS) * 20L;
            }
            if (t % 100 == 0) settle(level, point);
            Speech.tick(level);
            Newcomers.tick(level);
            Moves.tick(level);
        }
        routes.tick(level);
        spent += System.nanoTime() - from;
        if (t % 20 == 0) {
            load += (spent / 20.0 / 1e6 - load) * 0.1;
            spent = 0;
        }
    }

    /** Раз в секунду: сколько суток прошло. Обычно 20 тиков, во сне игроков (Better Days) — до 2200. */
    static void time(ServerLevel level) {
        long day = level.getDayTime();
        boolean fast = lastDay != NEVER && (day - lastDay > 100 || day < lastDay);
        if (rushing && !fast) calmAt = level.getGameTime();
        rushing = fast;
        lastDay = day;
    }

    /** Враг на поверхности деревни: монстр, разбойник или работающая машина ОРИОНа. Те, кто в пещерах под ней, не считаются. */
    static boolean danger(ServerLevel level, BlockPos point) {
        int r = ResidentConfig.get(ResidentConfig.ALARM_RADIUS);
        if (r == 0) return false;
        r = Village.extent(level.getServer(), r);
        return !level.getEntitiesOfClass(Mob.class, new AABB(point).inflate(r, 32, r), m -> m.isAlive() && (m instanceof Enemy || m instanceof OrionMachine o && !o.isShutDown()) && Spots.inside(level, m.blockPosition())
                && m.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, m.getBlockX(), m.getBlockZ()) - 3).isEmpty();
    }

    // ---------------------------------------------------------------- кровати и заселение

    static boolean isBed(BlockState s) {
        return s.is(Blocks.LIGHT_GRAY_BED) && s.getValue(BedBlock.PART) == BedPart.HEAD;
    }

    /** Кровать этого жителя годится: в деревне — светло-серая, у жильца в доме игрока (Р7) — любая, какую дал хозяин. */
    static boolean bedFor(ServerLevel level, String who, BlockState s) {
        if (ResidentData.get(level.getServer()).entry(who).lodge != 0) return s.getBlock() instanceof BedBlock && s.getValue(BedBlock.PART) == BedPart.HEAD;
        return isBed(s);
    }

    /** Р7: дом игрока, где живёт житель; null — живёт в деревне (или дом сняли). */
    @Nullable
    static PlayerHomes.Home lodging(ServerLevel level, String who) {
        int id = ResidentData.get(level.getServer()).entry(who).lodge;
        HomeData.Home h = id == 0 ? null : HomeData.get(level.getServer()).byId(id);
        return h == null ? null : h.walls();
    }

    /** Все светло-серые кровати деревни (изголовья). */
    static List<BlockPos> beds(ServerLevel level, BlockPos point) {
        return level.getPoiManager().getInSquare(t -> t.is(PoiTypes.HOME), point, Village.extent(level.getServer(), ResidentConfig.get(ResidentConfig.RADIUS)), PoiManager.Occupancy.ANY)
                .map(PoiRecord::getPos).filter(p -> level.isLoaded(p) && Spots.inside(level, p) && isBed(level.getBlockState(p))).toList();
    }

    /** Раз в пять секунд: отдать кровати, поставить недостающих, убрать лишних. */
    static void settle(ServerLevel level, BlockPos point) {
        ResidentData data = ResidentData.get(level.getServer());
        List<? extends String> off = ResidentConfig.get(ResidentConfig.DISABLED);
        data.all.forEach((who, e) -> {
            boolean gone = !Residents.ids().contains(who) || off.contains(who) || !Newcomers.here(level.getServer(), who) && !Smith.camps(level.getServer(), who); // кузнец за деревней — на своём месте
            if (gone && e.uuid != null) {
                Entity live = level.getEntity(e.uuid);
                if (live != null) live.discard();
                e.uuid = null;
                data.setDirty();
            }
            if (e.lodge != 0 && (gone || lodging(level, who) == null)) { // дом сняли — обратно в деревню
                e.lodge = 0;
                e.bed = null;
                data.setDirty();
            }
            // жилец дома игрока кровать не теряет: сломали — место за ним, хозяин поставит снова (иначе комната пропадала вместе с «Бумагой для соседа»)
            if (e.bed != null && (gone || e.lodge == 0 && level.isLoaded(e.bed) && !bedFor(level, who, level.getBlockState(e.bed)))) {
                e.bed = null;
                data.setDirty();
            }
        });
        PlayerHomes.refresh(level);
        List<String> order = new ArrayList<>(Residents.ids().stream().filter(i -> !off.contains(i) && !i.equals("elder") && Newcomers.here(level.getServer(), i)).sorted().toList());
        BlockPos elder = Elder.home(level.getServer());
        if (order.remove(Smith.ID)) order.add(0, Smith.ID); // раньше новичков: кровать у кузни — ему
        if (elder != null) order.add(0, "elder"); // первым: ему — ближняя к его месту
        List<String> lodgers = order.stream().filter(w -> data.entry(w).lodge != 0).toList();
        order.removeAll(lodgers); // жильцы домов игроков: кровать дал хозяин, деревня её не трогает
        for (String who : lodgers) exist(level, who, data.entry(who), data);
        for (String who : order) { // дом назначили другим — кровать в нём больше не его
            ResidentData.Entry e = data.entry(who);
            if (e.bed != null && !allowed(level, who, e.bed)) move(level, who, e, null, data);
        }
        List<BlockPos> free = new ArrayList<>(beds(level, point));
        for (String who : order) free.remove(data.entry(who).bed);
        for (String who : order) { // сначала жильцы — в свои дома
            ResidentData.Entry e = data.entry(who);
            List<BoundingBox> own = Marks.home(level.getServer(), who);
            if (own.isEmpty() || e.bed != null && Marks.inside(own, e.bed)) continue;
            BlockPos bed = free.stream().filter(b -> Marks.inside(own, b)).min(Comparator.naturalOrder()).orElse(null);
            if (bed == null) continue;
            free.remove(bed);
            if (e.bed != null) free.add(e.bed);
            move(level, who, e, bed, data);
        }
        for (String who : order) {
            ResidentData.Entry e = data.entry(who);
            BlockPos near = who.equals("elder") ? elder : point;
            BlockPos bed = e.bed != null ? null : free.stream().filter(b -> allowed(level, who, b)).min(Comparator.comparingDouble(b -> b.distSqr(near))).orElse(null);
            if (bed != null) {
                free.remove(bed);
                move(level, who, e, bed, data);
            }
            if (!who.equals("elder")) exist(level, who, e, data);
        }
    }

    /** Дом с жильцами — только для них. */
    private static boolean allowed(ServerLevel level, String who, BlockPos bed) {
        if (who.equals(Smith.ID)) return Smith.mayTake(level, bed); // до кузни — гость без кровати
        return !Marks.taken(level.getServer(), bed) || Marks.inside(Marks.home(level.getServer(), who), bed);
    }

    private static void move(ServerLevel level, String who, ResidentData.Entry e, @Nullable BlockPos bed, ResidentData data) {
        e.bed = bed;
        data.setDirty();
        Resident r = find(level, who);
        if (r == null) return;
        if (!who.equals("elder")) VillageCats.resident(r, home(level, who)); // у старосты дом свой — elderHome
        r.life().moved();
    }

    /** Житель есть; нет — поставить у дома. Ни разу не жил и кровати нет — ждём кровать. */
    private static void exist(ServerLevel level, String who, ResidentData.Entry e, ResidentData data) {
        if (e.uuid != null && level.getEntity(e.uuid) != null) {
            MISSING.remove(who);
            return;
        }
        if (e.uuid == null && e.bed == null && !who.equals(Smith.ID)) return; // кузнец живёт у костра и без кровати
        if (e.uuid != null && MISSING.merge(who, 1, Integer::sum) < 4) return; // мог быть в чанке, который ещё грузится
        BlockPos home = home(level, who);
        if (!level.isPositionEntityTicking(home)) return;
        MISSING.remove(who);
        Resident r = Residents.create(level, who, Vec3.atBottomCenterOf(home), level.random.nextFloat() * 360);
        VillageCats.resident(r, home);
        e.uuid = r.getUUID(); // до появления: иначе мир его не пустит
        data.setDirty();
        level.addFreshEntity(r);
        VivaCore.LOGGER.info("Viva Core: житель {} заселён", who);
    }

    /** Живой житель: староста тоже; null — нет или не загружен. */
    @Nullable
    static Resident find(ServerLevel level, String who) {
        if (who.equals("elder")) return Elder.entity(level.getServer()) instanceof Resident r ? r : null;
        UUID id = ResidentData.get(level.getServer()).entry(who).uuid;
        return id != null && level.getEntity(id) instanceof Resident r ? r : null;
    }

    /** Это место уже занял другой житель. */
    static boolean busy(ServerLevel level, Resident me, BlockPos at) {
        for (String who : Residents.ids()) {
            Resident r = who.equals(me.who()) ? null : find(level, who);
            if (r != null && at.equals(r.life().stand())) return true;
        }
        return false;
    }

    /** Где житель дома: место у своей кровати; кровати нет — у старосты его место, у остальных круг у точки. */
    static BlockPos home(ServerLevel level, String who) {
        if (Smith.camps(level.getServer(), who)) return Smith.camp(level.getServer());
        BlockPos bed = ResidentData.get(level.getServer()).entry(who).bed;
        if (bed != null && level.isLoaded(bed)) {
            PlayerHomes.Home lodge = lodging(level, who);
            BlockPos at = Spots.stand(level, bed, RandomSource.create(who.hashCode()), lodge == null ? null : lodge.cells);
            if (at != null) return at;
        }
        List<BoundingBox> own = Marks.home(level.getServer(), who); // дом есть, а кровати в нём ещё нет
        Spots.Spot inside = own.isEmpty() ? null : spots.pick(level, own, null, RandomSource.create(who.hashCode()));
        if (inside != null) return inside.stand();
        BlockPos elder = who.equals("elder") ? Elder.home(level.getServer()) : null;
        return elder != null ? elder : square(level, who);
    }

    /** Место жителя в кругу у точки деревни: у каждого своё, чтобы не стояли друг в друге. */
    static BlockPos square(ServerLevel level, String who) {
        BlockPos point = Village.point(level.getServer());
        if (point == null) return level.getSharedSpawnPos();
        List<String> ids = Residents.ids().stream().filter(w -> Newcomers.here(level.getServer(), w)).sorted().toList(); // незваные места в кругу не занимают
        double a = Mth.TWO_PI * Math.max(0, ids.indexOf(who)) / Math.max(1, ids.size());
        for (double r : new double[]{3, 2, 4, 1.5}) {
            BlockPos at = BlockPos.containing(point.getX() + 0.5 + Math.cos(a) * r, point.getY(), point.getZ() + 0.5 + Math.sin(a) * r);
            for (int dy : new int[]{0, 1, -1, 2, -2}) if (Spots.floor(level, at.above(dy))) return at.above(dy);
        }
        return point;
    }

    // ---------------------------------------------------------------- события

    private static void onJoin(EntityJoinLevelEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof Resident r) || Elder.isElder(r)) return;
        if (!r.getTags().contains(VillageCats.RESIDENT)) return;
        ResidentData.Entry x = ResidentData.get(level.getServer()).all.get(r.who());
        if (x == null || !r.getUUID().equals(x.uuid)) e.setCanceled(true); // прежний, из старого чанка
    }

    /** Тревога: случайный удар игрока по жителю ничего не значит — ни урона, ни репутации (решение Батыра 21.12, п. 6). */
    private static void onDamage(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof Resident r) || !(r.level() instanceof ServerLevel level) || !owns(r)) return;
        if (Danger.mechanism(level, e.getSource(), r.blockPosition())) { // Р7: механизм — сразу к двери, урона нет, день не пропал
            e.setCanceled(true);
            r.life().jolted(level);
            return;
        }
        if (alarm(level) && e.getSource().getEntity() instanceof ServerPlayer) {
            e.setCanceled(true);
            return;
        }
        if (e.getSource().getEntity() instanceof Player p) { // ударили: сам сердится, соседи удивляются
            feel(level, r.blockPosition(), 12, Emotion.SCARED, p);
            r.feel(Emotion.ANGRY);
            Speech.bubble(r, "feel.hit");
        }
    }

    /** Все жители ближе radius к месту что-то почувствовали; cause — на кого посмотреть. */
    static void feel(ServerLevel level, BlockPos at, int radius, Emotion e, @Nullable Player cause) {
        for (Resident r : level.getEntitiesOfClass(Resident.class, new AABB(at).inflate(radius))) {
            if (!owns(r) || r.isSleeping()) continue;
            r.feel(e);
            if (cause != null) r.getLookControl().setLookAt(cause);
        }
    }

    /** /viva admin residents — кто где живёт и что делает; reset — расселить заново. */
    private static void onCommands(RegisterCommandsEvent e) {
        // игрок: свой дом — дверь под взглядом; remove — снять
        e.getDispatcher().register(Commands.literal("viva").then(Commands.literal("village").then(Commands.literal("home").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayerOrException();
            BlockPos looked = p.pick(6, 0, false) instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK ? b.getBlockPos() : null;
            PlayerHomes.Result res = PlayerHomes.mark(p, looked);
            Component text = Component.translatable("vivacore.resident.home." + res.key(), res.arg());
            if (res.key().equals("marked")) ctx.getSource().sendSuccess(() -> text, false);
            else ctx.getSource().sendFailure(text);
            return res.key().equals("marked") ? 1 : 0;
        }).then(Commands.literal("remove").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayerOrException();
            boolean had = unmark(ctx.getSource().getServer(), p.getUUID());
            ctx.getSource().sendSuccess(() -> Component.translatable(had ? "vivacore.resident.home.removed" : "vivacore.resident.home.none"), false);
            return had ? 1 : 0;
        })))));
        // оператор: дома игроков и снять отметку с чужого
        e.getDispatcher().register(Commands.literal("viva").then(Commands.literal("admin").then(Commands.literal("residents")
                .requires(s -> s.hasPermission(VivaConfig.homeCommandPermission()))
                .then(Commands.literal("homes").executes(Population::homes))
                .then(Commands.literal("home").then(Commands.literal("remove").then(Commands.argument("player", GameProfileArgument.gameProfile()).executes(ctx -> {
                    int n = 0;
                    for (var profile : GameProfileArgument.getGameProfiles(ctx, "player")) if (unmark(ctx.getSource().getServer(), profile.getId())) n++;
                    int done = n;
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.resident.home.admin_removed", done), true);
                    return n;
                })))))));
        // Р7: подселить жителя в дом игрока (пока — оператор; печать из Р2 потом), выселить, пробная прогулка
        e.getDispatcher().register(Commands.literal("viva").then(Commands.literal("admin").then(Commands.literal("residents")
                .requires(s -> s.hasPermission(VivaConfig.homeCommandPermission()))
                .then(Commands.literal("lodge").then(Commands.argument("who", com.mojang.brigadier.arguments.StringArgumentType.word()).suggests(Population::suggestWho)
                        .then(Commands.argument("player", GameProfileArgument.gameProfile()).executes(ctx -> lodge(ctx, null))
                                .then(Commands.argument("bed", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> lodge(ctx, net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "bed")))))))
                .then(Commands.literal("unlodge").then(Commands.argument("who", com.mojang.brigadier.arguments.StringArgumentType.word()).suggests(Population::suggestWho)
                        .executes(ctx -> {
                            String who = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "who");
                            boolean had = unlodge(ctx.getSource().getServer().overworld(), who);
                            ctx.getSource().sendSuccess(() -> Component.translatable(had ? "vivacore.resident.lodge.left" : "vivacore.resident.lodge.not", who), true);
                            return had ? 1 : 0;
                        })))
                .then(Commands.literal("trial").then(Commands.argument("who", com.mojang.brigadier.arguments.StringArgumentType.word()).suggests(Population::suggestWho)
                        .executes(Population::trial))))));
        e.getDispatcher().register(Commands.literal("viva").then(Commands.literal("admin").then(Commands.literal("residents")
                .requires(s -> s.hasPermission(VivaConfig.homeCommandPermission()))
                .executes(Population::list)
                .then(Commands.literal("reset").executes(ctx -> {
                    int n = clear(ctx.getSource().getServer().overworld());
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.resident.command.reset", n), true);
                    return n;
                })))));
    }

    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestWho(CommandContext<CommandSourceStack> ctx,
            com.mojang.brigadier.suggestion.SuggestionsBuilder b) {
        return net.minecraft.commands.SharedSuggestionProvider.suggest(Residents.ids().stream().filter(w -> !w.equals("elder")), b);
    }

    /** Подселить: кровать — указанная или ближняя к входу в доме этого игрока, любого цвета. */
    private static int lodge(CommandContext<CommandSourceStack> ctx, @Nullable BlockPos bedAt) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerLevel level = src.getServer().overworld();
        String who = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "who");
        if (!Residents.ids().contains(who) || who.equals("elder")) {
            src.sendFailure(Component.translatable("vivacore.resident.lodge.who", who));
            return 0;
        }
        int n = 0;
        for (var profile : GameProfileArgument.getGameProfiles(ctx, "player")) {
            String key = lodge(level, who, profile.getId(), bedAt);
            if (key.equals("done")) n++;
            if (key.equals("done")) src.sendSuccess(() -> Component.translatable("vivacore.resident.lodge.done", who, profile.getName()), true);
            else src.sendFailure(Component.translatable("vivacore.resident.lodge." + key, who, profile.getName()));
        }
        return n;
    }

    /** Подселить жителя к игроку. Вернёт ключ ответа: done, home (дома нет), bed (кровати в доме нет), taken (кровать занята другим). */
    static String lodge(ServerLevel level, String who, UUID owner, @Nullable BlockPos bedAt) {
        BlockPos bed = bedAt != null ? head(level, bedAt) : null;
        List<PlayerHomes.Home> own = PlayerHomes.homes(level.getServer()).walled().stream().filter(h -> h.members().contains(owner)).map(HomeData.Home::walls).toList();
        if (own.isEmpty()) return "home";
        if (bedAt != null) return own.stream().filter(h -> bed != null && touches(h, bed)).findFirst().map(h -> lodge(level, who, h, bed)).orElse("bed");
        return lodge(level, who, own.getFirst(), null);
    }

    /** Подселить в этот дом: на эту кровать (изголовье, уже проверена) или на ближнюю к входу. */
    static String lodge(ServerLevel level, String who, PlayerHomes.Home home, @Nullable BlockPos bed) {
        ResidentData data = ResidentData.get(level.getServer());
        if (bed == null) {
            BlockPos door = home.door;
            bed = home.cells.longStream().mapToObj(BlockPos::of).flatMap(c -> java.util.Arrays.stream(net.minecraft.core.Direction.values()).map(c::relative))
                    .map(p -> head(level, p)).filter(java.util.Objects::nonNull).distinct().min(Comparator.comparingDouble(p -> p.distSqr(door))).orElse(null);
        }
        if (bed == null) return "bed";
        for (var other : data.all.entrySet()) if (!other.getKey().equals(who) && bed.equals(other.getValue().bed)) return "taken";
        ResidentData.Entry e = data.entry(who);
        e.lodge = home.home.id();
        home.home.rooms().remove(bed);
        HomeData.get(level.getServer()).setDirty();
        move(level, who, e, bed, data);
        routes.forget();
        return "done";
    }

    /** Выселить: обратно в деревню, кровать там раздаст {@link #settle}. */
    static boolean unlodge(ServerLevel level, String who) {
        ResidentData data = ResidentData.get(level.getServer());
        ResidentData.Entry e = data.entry(who);
        if (e.lodge == 0) return false;
        e.lodge = 0;
        move(level, who, e, null, data);
        return true;
    }

    @Nullable
    static BlockPos head(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        if (!(s.getBlock() instanceof BedBlock)) return null;
        return s.getValue(BedBlock.PART) == BedPart.HEAD ? at.immutable() : at.relative(s.getValue(BedBlock.FACING)).immutable();
    }

    static boolean touches(PlayerHomes.Home home, BlockPos at) {
        for (var d : net.minecraft.core.Direction.values()) if (home.inside(at.relative(d))) return true;
        return home.inside(at);
    }

    /**
     * Пробная прогулка (Р7): пройти сейчас от круга у точки деревни до места у кровати жильца. Удалась — путь зелёным, нет — помеха красным и
     * причина. Для печати ордера (Р2) — {@link #trial(ServerLevel, String)}.
     */
    private static int trial(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        ServerLevel level = src.getServer().overworld();
        String who = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "who");
        Routes.Trial t = trial(level, who);
        if (t == null) {
            src.sendFailure(Component.translatable("vivacore.resident.trial.none", who));
            return 0;
        }
        ServerPlayer p = src.getPlayer();
        if (t.ok()) {
            src.sendSuccess(() -> Component.translatable("vivacore.resident.trial.ok", who, t.route().size()), false);
            if (p != null) for (BlockPos c : t.route()) level.sendParticles(p, ParticleTypes.HAPPY_VILLAGER, true, c.getX() + 0.5, c.getY() + 0.3, c.getZ() + 0.5, 2, 0.1, 0.1, 0.1, 0);
            return 1;
        }
        BlockPos at = t.where();
        Component what = Component.translatable("vivacore.resident.trial.reason." + t.reason(),
                at == null ? "" : level.getBlockState(at).getBlock().getName());
        src.sendFailure(Component.translatable("vivacore.resident.trial.fail", who, what, at == null ? "?" : at.getX() + " " + at.getY() + " " + at.getZ()));
        if (p != null && at != null) level.sendParticles(p, new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1, 0.1f, 0.1f), 2),
                true, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 40, 0.3, 0.4, 0.3, 0);
        return 0;
    }

    /** Пробная прогулка жильца: от круга у точки деревни до места у его кровати по его дому. null — не жилец или нет кровати. */
    @Nullable
    static Routes.Trial trial(ServerLevel level, String who) {
        PlayerHomes.Home home = lodging(level, who);
        BlockPos bed = ResidentData.get(level.getServer()).entry(who).bed;
        return home == null || bed == null ? null : trial(level, who, home, bed);
    }

    /** То же до подселения: дом и кровать, ещё ничьи. home null — кровать в деревне. */
    static Routes.Trial trial(ServerLevel level, String who, @Nullable PlayerHomes.Home home, BlockPos bed) {
        LongOpenHashSet cells = home == null ? null : home.cells;
        BlockPos stand = Spots.stand(level, bed, RandomSource.create(who.hashCode()), cells);
        if (stand == null) return new Routes.Trial(null, "bed", bed);
        return routes.trial(level, square(level, who), stand, cells);
    }

    static boolean unmark(MinecraftServer server, UUID owner) {
        boolean had = PlayerHomes.homes(server).unmark(owner);
        if (had) routes.forget();
        return had;
    }

    private static int homes(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        List<PlayerHomes.Home> all = PlayerHomes.homes(src.getServer()).walled().stream().map(HomeData.Home::walls).toList();
        if (all.isEmpty()) src.sendSuccess(() -> Component.translatable("vivacore.resident.home.list_none"), false);
        long day = src.getServer().overworld().getDayTime() / 24000;
        all.forEach(h -> {
            var names = HomeData.get(src.getServer()).knownNames();
            String who = h.owners().isEmpty() ? "—" : String.join(", ", h.owners().stream().map(id -> names.containsKey(id) ? names.get(id)
                    : src.getServer().getProfileCache() == null ? id.toString() : src.getServer().getProfileCache().get(id).map(GameProfile::getName).orElse(id.toString())).toList());
            String visit = h.visitDay < 0 ? "—" : String.valueOf(day - h.visitDay);
            src.sendSuccess(() -> Component.translatable("vivacore.resident.home.line", who, h.door.toShortString(), h.cells.size(), visit), false);
        });
        return all.size();
    }

    /** Убрать всех, кроме старосты, и забыть кровати. Через несколько секунд заселятся снова. */
    static int clear(ServerLevel level) {
        ResidentData data = ResidentData.get(level.getServer());
        int n = 0;
        for (String who : List.copyOf(data.all.keySet())) {
            Resident r = who.equals("elder") ? null : find(level, who);
            if (r == null) continue;
            r.discard();
            n++;
        }
        data.all.clear();
        data.setDirty();
        MISSING.clear();
        return n;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        ServerLevel level = src.getServer().overworld();
        BlockPos point = Village.point(src.getServer());
        if (point == null || !ResidentConfig.get(ResidentConfig.ENABLED)) {
            src.sendFailure(Component.translatable(point == null ? "vivacore.village.unknown" : "vivacore.resident.command.off"));
            return 0;
        }
        int n = 0;
        for (String who : Residents.ids().stream().sorted().toList()) {
            Resident live = find(level, who);
            BlockPos bed = ResidentData.get(src.getServer()).entry(who).bed;
            Component name = Component.translatable("vivacore.resident." + who + ".name");
            Component where = bed == null ? Component.translatable("vivacore.resident.command.no_bed") : Component.literal(bed.toShortString());
            if (live != null) {
                n++;
                String doing = live.life().doing(), at = live.blockPosition().toShortString();
                src.sendSuccess(() -> Component.translatable("vivacore.resident.command.line", name, doing, at, where), false);
            } else {
                src.sendSuccess(() -> Component.translatable("vivacore.resident.command.away", name, where), false);
            }
        }
        int beds = beds(level, point).size();
        src.sendSuccess(() -> Component.translatable("vivacore.resident.command.total", beds, String.format(Locale.ROOT, "%.3f", load)), false);
        return n;
    }
}
