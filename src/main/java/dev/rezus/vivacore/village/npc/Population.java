package dev.rezus.vivacore.village.npc;

import com.mojang.brigadier.context.CommandContext;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.village.Elder;
import dev.rezus.vivacore.village.Marks;
import dev.rezus.vivacore.village.Village;
import dev.rezus.vivacore.village.VillageCats;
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
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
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
    }

    static void reset() {
        spots = new Spots();
        routes = new Routes();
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

    private static void onTick(ServerTickEvent.Post e) {
        ServerLevel level = e.getServer().overworld();
        BlockPos point = Village.point(e.getServer());
        if (point == null || !ResidentConfig.get(ResidentConfig.ENABLED) || !level.isPositionEntityTicking(point)) return;
        long from = System.nanoTime();
        spots.tick(level, point);
        int t = e.getServer().getTickCount();
        if (t % 20 == 0) {
            time(level);
            if (danger(level, point)) alarmUntil = level.getGameTime() + 20 + ResidentConfig.get(ResidentConfig.ALARM_SECONDS) * 20L;
            if (t % 100 == 0) settle(level, point);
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
        return !level.getEntitiesOfClass(Mob.class, new AABB(point).inflate(r, 32, r), m -> m.isAlive() && (m instanceof Enemy || m instanceof OrionMachine o && !o.isShutDown()) && Spots.inside(level, m.blockPosition())
                && m.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, m.getBlockX(), m.getBlockZ()) - 3).isEmpty();
    }

    // ---------------------------------------------------------------- кровати и заселение

    static boolean isBed(BlockState s) {
        return s.is(Blocks.LIGHT_GRAY_BED) && s.getValue(BedBlock.PART) == BedPart.HEAD;
    }

    /** Все светло-серые кровати деревни (изголовья). */
    static List<BlockPos> beds(ServerLevel level, BlockPos point) {
        return level.getPoiManager().getInSquare(t -> t.is(PoiTypes.HOME), point, ResidentConfig.get(ResidentConfig.RADIUS), PoiManager.Occupancy.ANY)
                .map(PoiRecord::getPos).filter(p -> level.isLoaded(p) && Spots.inside(level, p) && isBed(level.getBlockState(p))).toList();
    }

    /** Раз в пять секунд: отдать кровати, поставить недостающих, убрать лишних. */
    static void settle(ServerLevel level, BlockPos point) {
        ResidentData data = ResidentData.get(level.getServer());
        List<? extends String> off = ResidentConfig.get(ResidentConfig.DISABLED);
        data.all.forEach((who, e) -> {
            boolean gone = !Residents.ids().contains(who) || off.contains(who);
            if (gone && e.uuid != null) {
                Entity live = level.getEntity(e.uuid);
                if (live != null) live.discard();
                e.uuid = null;
                data.setDirty();
            }
            if (e.bed != null && (gone || level.isLoaded(e.bed) && !isBed(level.getBlockState(e.bed)))) {
                e.bed = null;
                data.setDirty();
            }
        });
        List<String> order = new ArrayList<>(Residents.ids().stream().filter(i -> !off.contains(i) && !i.equals("elder")).sorted().toList());
        BlockPos elder = Elder.home(level.getServer());
        if (elder != null) order.add(0, "elder"); // первым: ему — ближняя к его месту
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
        if (e.uuid == null && e.bed == null) return;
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
        BlockPos bed = ResidentData.get(level.getServer()).entry(who).bed;
        if (bed != null && level.isLoaded(bed)) {
            BlockPos at = Spots.stand(level, bed, RandomSource.create(who.hashCode()));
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
        List<String> ids = Residents.ids().stream().sorted().toList();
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
        if (e.getEntity() instanceof Resident r && r.level() instanceof ServerLevel level && alarm(level)
                && e.getSource().getEntity() instanceof ServerPlayer && owns(r)) e.setCanceled(true);
    }

    /** /viva admin residents — кто где живёт и что делает; reset — расселить заново. */
    private static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("viva").then(Commands.literal("admin").then(Commands.literal("residents")
                .requires(s -> s.hasPermission(VivaConfig.homeCommandPermission()))
                .executes(Population::list)
                .then(Commands.literal("reset").executes(ctx -> {
                    int n = clear(ctx.getSource().getServer().overworld());
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.resident.command.reset", n), true);
                    return n;
                })))));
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
