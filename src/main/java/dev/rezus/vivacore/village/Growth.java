package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.project.Project;
import dev.rezus.vivacore.village.npc.Population;
import dev.rezus.vivacore.village.npc.ResidentConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

/**
 * Деревня растёт (Р6). Печать строителя приносит землю ({@link Land}) и очки, очки — уровень: дальше можно строить, больше жителей и заказов.
 * Последний уровень ждёт ещё и готового «Пускового комплекса». Уровень и граница назад не идут.
 * <p>
 * Раз в пять секунд сверяемся с участками ({@link Plot}) и домами ({@link HomeData}): так же засчитывается всё, что приняли до Р6. Числа —
 * в {@link ResidentConfig}, от {@code villageLevels} и ниже. Номеров в «09 Тесты» нет — {@code GrowthGameTests}.
 */
public final class Growth {
    private Growth() {}

    /** Местных было восемь (со старостой): они занимают места с самого начала. */
    static final int LOCALS = 8;
    /** Названий уровней в lang — столько ({@code vivacore.village.level.N}). */
    static final int NAMES = 5;
    private static final int SHOW_TICKS = 1200, SHOW_NEAR = 40;

    /** Уровень: со скольких очков, на сколько блоков от старой границы строить, сколько жителей, сколько заказов сверх обычного. */
    public record Step(int points, int reach, int residents, int orders) {
        @Nullable
        public static Step parse(String line) {
            String[] p = line.split("\\|");
            try {
                Step s = p.length == 4 ? new Step(Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()), Integer.parseInt(p[2].trim()), Integer.parseInt(p[3].trim())) : null;
                return s == null || s.points < 0 || s.reach < 0 || s.residents < 0 || s.orders < 0 ? null : s;
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    /** Кому сейчас видна граница: игрок → до какого тика. */
    private static final Map<UUID, Integer> SHOWN = new HashMap<>();
    private static List<? extends String> source;
    private static List<Step> steps = List.of();

    static void register(IEventBus bus) {
        bus.addListener((ServerTickEvent.Post e) -> {
            MinecraftServer server = e.getServer();
            int t = server.getTickCount();
            if (t % 100 == 0) {
                sync(server);
                if (server.getPlayerCount() > 0) advance(server); // праздник без гостей не начинаем
            }
            if (t % 10 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) draw(p, t);
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SHOWN.remove(e.getEntity().getUUID()));
        bus.addListener((ServerStoppedEvent e) -> SHOWN.clear());
    }

    // ---------------------------------------------------------------- уровни

    static List<Step> steps() {
        List<? extends String> s = ResidentConfig.get(ResidentConfig.LEVELS);
        if (s != source) {
            List<Step> out = new ArrayList<>();
            for (String line : s) {
                Step st = Step.parse(line);
                if (st == null || out.size() == NAMES) VivaCore.LOGGER.warn("Viva Core: уровни деревни — строка пропущена: {}", line);
                else out.add(st);
            }
            if (out.isEmpty()) out.add(new Step(0, 24, LOCALS, 0));
            steps = List.copyOf(out);
            source = s;
        }
        return steps;
    }

    /** Принята хотя бы одна постройка такого вида: домик для соседа или большое здание. */
    public static boolean accepted(MinecraftServer server, Land.Kind kind) {
        for (Land l : VillageData.get(server).lands) if (l.counted && l.kind == kind) return true;
        return false;
    }

    /** Уровень деревни, с 1. */
    public static int level(MinecraftServer server) {
        return Math.clamp(VillageData.get(server).level, 1, steps().size());
    }

    static Step step(MinecraftServer server) {
        return steps().get(level(server) - 1);
    }

    static Component name(int level) {
        return Component.translatable("vivacore.village.level." + level);
    }

    /** Очки роста за всё принятое и за новых жителей. */
    public static int points(MinecraftServer server) {
        VillageData d = VillageData.get(server);
        int sum = d.newcomers.size() * ResidentConfig.get(ResidentConfig.POINTS_RESIDENT);
        for (Land l : d.lands) if (l.counted) sum += points(l.kind);
        return sum;
    }

    private static int points(Land.Kind kind) {
        return ResidentConfig.get(switch (kind) {
            case HOUSE -> ResidentConfig.POINTS_HOUSE;
            case HOME -> ResidentConfig.POINTS_HOME;
            case BUILDING -> ResidentConfig.POINTS_BUILDING;
        });
    }

    /** Сколько заказов на доске сверх {@code orders.perDay}. */
    public static int orders(MinecraftServer server) {
        return step(server).orders();
    }

    // ---------------------------------------------------------------- места для жителей (их берёт Р5)

    /** Сколько жителей помещается в деревне на этом уровне, со старостой. */
    public static int limit(MinecraftServer server) {
        return step(server).residents();
    }

    /** Сколько ещё жителей можно позвать; 0 — мест нет. */
    /** Мобы Spore в загруженной границе деревни: заказ на заражённых выпадает, только когда они рядом (Order.sporeNear). */
    static boolean sporeNear(MinecraftServer server) {
        VillageData d = VillageData.get(server);
        if (d.point == null) return false;
        int r = Village.extent(server, dev.rezus.vivacore.VivaConfig.villageRadius());
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(d.point).inflate(r, 64, r);
        return !server.overworld().getEntities((net.minecraft.world.entity.Entity) null, box,
                e -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("spore")).isEmpty();
    }

    /** Жителей в деревне: местные со старостой и пришедшие новички (общая доска — заказов по ним). */
    public static int residents(MinecraftServer server) {
        return LOCALS + VillageData.get(server).newcomers.size();
    }

    public static int free(MinecraftServer server) {
        return Math.max(0, limit(server) - LOCALS - VillageData.get(server).newcomers.size());
    }

    /** Приехал новый житель: занял место, деревне — очки. Второй раз тот же не считается. false — уже приехал. */
    public static boolean arrived(MinecraftServer server, String who) {
        VillageData d = VillageData.get(server);
        if (!d.newcomers.add(who)) return false;
        d.setDirty();
        return true;
    }

    // ---------------------------------------------------------------- земля

    /** Сверить землю с принятыми участками и домами. Вызов дешёвый и повторный: что уже записано, не меняется. */
    static void sync(MinecraftServer server) {
        VillageData d = VillageData.get(server);
        if (d.point == null && d.box == null) return;
        for (Plot p : d.plots) {
            if (p.state != Plot.State.ACCEPTED) continue;
            if (!Builds.COTTAGE.equals(p.building)) put(server, d, first(d, p).key(), Land.Kind.BUILDING, p.box, false); // здание — одно, сколько раз его ни строй
            else if (d.lands.stream().noneMatch(l -> l.key.startsWith("home_") && l.counted && stands(l, p.box))) put(server, d, p.key(), Land.Kind.HOUSE, p.box, false); // Р5: домик жителя — как дом
        }
        for (HomeData.Home h : HomeData.get(server).all()) {
            boolean players = !h.members().isEmpty(), stamped = h.approved() && players;
            if (!stamped && h.rooms().isEmpty()) continue; // дом отметил сам игрок, печати нет
            put(server, d, "home_" + h.id(), stamped ? Land.Kind.HOME : Land.Kind.HOUSE, box(h), players);
        }
        int reach = step(server).reach();
        for (Land l : d.lands) {
            if (l.joined || l.box == null || l.kind != Land.Kind.BUILDING && !core(d, l.box, reach)) continue;
            l.joined = true;
            d.setDirty();
        }
    }

    /** Стены дома с крышей; стены не нашлись — место вокруг точки дома. */
    @Nullable
    private static BoundingBox box(HomeData.Home h) {
        if (h.walls() != null && !h.walls().cells().isEmpty()) {
            int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
            for (var it = h.walls().cells().iterator(); it.hasNext(); ) {
                long c = it.nextLong();
                int x = BlockPos.getX(c), y = BlockPos.getY(c), z = BlockPos.getZ(c);
                x0 = Math.min(x0, x);
                y0 = Math.min(y0, y);
                z0 = Math.min(z0, z);
                x1 = Math.max(x1, x);
                y1 = Math.max(y1, y);
                z1 = Math.max(z1, z);
            }
            return new BoundingBox(x0 - 1, y0 - 1, z0 - 1, x1 + 1, y1 + 1, z1 + 1);
        }
        return h.pos() == null || h.pos().dimension() != Level.OVERWORLD ? null : new BoundingBox(h.pos().pos()).inflatedBy(3);
    }

    private static void put(MinecraftServer server, VillageData d, String key, Land.Kind kind, @Nullable BoundingBox box, boolean players) {
        Land at = null;
        boolean known = false;
        for (Land l : d.lands) {
            if (l.key.equals(key)) {
                known |= l.counted;
                if (at == null && (box == null || l.box == null || l.box.intersects(box))) at = l;
            }
        }
        // дом одобрили заново под другим номером, а стоит он там же: земля и очки прежние
        if (at == null && !known && box != null && kind != Land.Kind.BUILDING) {
            for (Land l : d.lands) if (l.kind != Land.Kind.BUILDING && l.box != null && l.box.intersects(box) && gone(server, l.key)
                    && (!l.key.startsWith("plot_") || l.box.isInside(box.getCenter()))) at = l; // домик жителя стал домом игрока — если дом на его участке, а не рядом
            if (at != null) {
                at.key = key;
                d.setDirty();
            }
        }
        if (at == null) {
            at = new Land(key, kind, box);
            at.counted = !known;
            d.lands.add(at);
            d.setDirty();
        }
        if (box != null && at.grow(box)) d.setDirty();
        if (kind.ordinal() > at.kind.ordinal()) { // домик для соседа стал домом игрока
            at.kind = kind;
            d.setDirty();
        }
        if (players != at.players) {
            at.players = players;
            d.setDirty();
        }
    }

    /** Первый принятый участок с этим же зданием: под его ключом земля и очки. */
    private static Plot first(VillageData d, Plot p) {
        for (Plot o : d.plots) if (o.state == Plot.State.ACCEPTED && o.building.equals(p.building)) return o;
        return p;
    }

    /** Дом стоит на этом участке, а не по соседству: середина внутри. */
    private static boolean stands(Land home, BoundingBox plot) {
        return home.box != null && plot.isInside(home.box.getCenter());
    }

    private static boolean gone(MinecraftServer server, String key) {
        for (HomeData.Home h : HomeData.get(server).all()) if (key.equals("home_" + h.id())) return false;
        return true;
    }

    /** Не дальше margin от старой границы: коробка, а без неё — круг вокруг точки. */
    static boolean core(VillageData d, int x, int z, int margin) {
        if (d.box != null && x >= d.box.minX() - margin && x <= d.box.maxX() + margin && z >= d.box.minZ() - margin && z <= d.box.maxZ() + margin) return true;
        return d.point != null && Math.hypot(x - d.point.getX(), z - d.point.getZ()) <= dev.rezus.vivacore.VivaConfig.villageRadius() + margin;
    }

    private static boolean core(VillageData d, BoundingBox b, int margin) {
        BlockPos c = b.getCenter();
        return core(d, c.getX(), c.getZ(), margin);
    }

    /** Здесь уже можно ставить здание: уровень пускает строить так далеко от старой границы. */
    static boolean reachable(MinecraftServer server, BlockPos at) {
        return core(VillageData.get(server), at.getX(), at.getZ(), step(server).reach());
    }

    static int strip() {
        return ResidentConfig.get(ResidentConfig.STRIP);
    }

    /** Одобренный дом этого игрока, или место у его стен (margin): тут жильцы из свидетельства ломают без штрафа. */
    static boolean own(MinecraftServer server, UUID who, BlockPos at, int margin) {
        HomeData.Home h = HomeData.get(server).homeOf(who).orElse(null);
        if (h == null) return false;
        String key = "home_" + h.id();
        for (Land l : VillageData.get(server).lands) if (l.key.equals(key) && l.has(at.getX(), at.getY(), at.getZ(), margin)) return true;
        return false;
    }

    /** Живут по одному свидетельству. */
    static boolean housemates(MinecraftServer server, UUID a, UUID b) {
        return HomeData.get(server).homeOf(a).map(h -> h.members().contains(b)).orElse(false);
    }

    // ---------------------------------------------------------------- новый уровень

    /** Очков (и, для последнего, «Пускового комплекса») хватает на следующий уровень: поднять на один. true — подняли. */
    static boolean advance(MinecraftServer server) {
        VillageData d = VillageData.get(server);
        int next = level(server) + 1;
        if (d.point == null && d.box == null || next > steps().size() || points(server) < steps().get(next - 1).points() || waits(server, next)) return false;
        d.level = next;
        d.levelDay = Builds.day(server);
        d.setDirty();
        sync(server); // дальние дома теперь в границе
        celebrate(server, next);
        return true;
    }

    /** Последний уровень ждёт «Пускового комплекса». */
    private static boolean waits(MinecraftServer server, int level) {
        return level == NAMES && !Project.ready(server);
    }

    /** Колокол, слово старосты, флаг каждому, кто в игре, салют над деревней. */
    private static void celebrate(MinecraftServer server, int level) {
        Component up = Component.translatable("vivacore.village.level.up", name(level));
        Component elder = Component.translatable("vivacore.elder.name").append(": ").append(Component.translatable("vivacore.village.level." + level + ".elder"));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(up);
            p.sendSystemMessage(elder);
            p.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.AMBIENT, 1f, 1f);
            ItemStack flag = flag(level);
            if (!p.getInventory().add(flag)) p.drop(flag, false);
        }
        VillageData d = VillageData.get(server);
        ServerLevel world = server.overworld();
        BlockPos at = d.point != null ? d.point : d.box.getCenter();
        if (!world.isPositionEntityTicking(at)) return;
        Project.fireworks(world, world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, at));
        Population.rejoice(world, at);
    }

    /** Флаг уровня: знамя с его именем. */
    static ItemStack flag(int level) {
        Item[] colors = {Items.WHITE_BANNER, Items.LIME_BANNER, Items.YELLOW_BANNER, Items.ORANGE_BANNER, Items.LIGHT_BLUE_BANNER};
        ItemStack flag = new ItemStack(colors[level - 1]);
        flag.set(DataComponents.ITEM_NAME, Component.translatable("vivacore.village.flag", name(level)));
        return flag;
    }

    /** Что житель скажет о новом уровне; null — нечего или уже отвыкли удивляться. */
    @Nullable
    static Component voice(MinecraftServer server, String who) {
        int level = level(server);
        if (level < 2 || Builds.day(server) - VillageData.get(server).levelDay >= ResidentConfig.get(ResidentConfig.LEVEL_TALK)) return null;
        List<String> says = switch (level) {
            case 2 -> List.of("counter", "grumbler");
            case 3 -> List.of("trader", "gardener");
            case 4 -> List.of("painter", "reader");
            default -> List.of("fisher", "reader");
        };
        return says.contains(who) ? Component.translatable("vivacore.resident." + who + ".level." + level) : null;
    }

    // ---------------------------------------------------------------- показать игрокам

    /** Староста: какой уровень и чего не хватает до следующего. */
    static MutableComponent tell(MinecraftServer server) {
        int level = level(server), next = level + 1;
        Step s = step(server);
        MutableComponent out = Component.translatable("vivacore.village.level.now", name(level), s.reach(), LOCALS + VillageData.get(server).newcomers.size(), s.residents());
        out.append("\n");
        if (next > steps().size()) return out.append(Component.translatable("vivacore.village.level.top"));
        int left = steps().get(next - 1).points() - points(server);
        if (left > 0) {
            out.append(Component.translatable("vivacore.village.level.left", name(next), left, ResidentConfig.get(ResidentConfig.POINTS_BUILDING),
                    ResidentConfig.get(ResidentConfig.POINTS_HOME), ResidentConfig.get(ResidentConfig.POINTS_HOUSE), ResidentConfig.get(ResidentConfig.POINTS_RESIDENT)));
        }
        if (waits(server, next)) out.append(left > 0 ? "\n" : "").append(Component.translatable("vivacore.village.level.project", name(next)));
        return out;
    }

    /** Показать игроку границу огоньками на минуту. */
    static void show(ServerPlayer p) {
        SHOWN.put(p.getUUID(), p.server.getTickCount() + SHOW_TICKS);
    }

    private static void draw(ServerPlayer p, int tick) {
        boolean stake = p.getMainHandItem().is(Builds.STAKE.get()) || p.getOffhandItem().is(Builds.STAKE.get());
        Integer until = SHOWN.get(p.getUUID());
        if (until != null && until < tick) SHOWN.remove(p.getUUID());
        if (until == null && !stake || p.level().dimension() != Level.OVERWORLD) return;
        VillageData d = VillageData.get(p.server);
        if (stake) outline(p, List.of(old(d, step(p.server).reach())), new DustParticleOptions(new Vector3f(0.35f, 0.7f, 1f), 1.4f)); // досюда можно строить
        if (until == null) return;
        List<BoundingBox> all = new ArrayList<>(List.of(old(d, 0)));
        for (Land l : d.lands) if (l.joined && l.box != null) all.add(l.box.inflatedBy(strip()));
        outline(p, all, new DustParticleOptions(new Vector3f(1f, 0.6f, 0.15f), 1.4f));
    }

    /** Старая граница, раздвинутая на margin; коробки нет — квадрат вокруг точки. */
    private static BoundingBox old(VillageData d, int margin) {
        BoundingBox b = d.box != null ? d.box : d.point != null ? new BoundingBox(d.point).inflatedBy(dev.rezus.vivacore.VivaConfig.villageRadius()) : new BoundingBox(BlockPos.ZERO);
        return b.inflatedBy(margin);
    }

    /** Край нескольких прямоугольников по земле — только рядом с игроком и только там, где он не внутри соседнего. */
    private static void outline(ServerPlayer p, List<BoundingBox> all, DustParticleOptions color) {
        int px = p.getBlockX(), pz = p.getBlockZ();
        for (BoundingBox b : all) {
            for (int x = Math.max(b.minX(), px - SHOW_NEAR); x <= Math.min(b.maxX(), px + SHOW_NEAR); x++) {
                dot(p, all, b, x, b.minZ(), color);
                dot(p, all, b, x, b.maxZ(), color);
            }
            for (int z = Math.max(b.minZ(), pz - SHOW_NEAR); z <= Math.min(b.maxZ(), pz + SHOW_NEAR); z++) {
                dot(p, all, b, b.minX(), z, color);
                dot(p, all, b, b.maxX(), z, color);
            }
        }
    }

    private static void dot(ServerPlayer p, List<BoundingBox> all, BoundingBox own, int x, int z, DustParticleOptions color) {
        if (Math.abs(x - p.getBlockX()) > SHOW_NEAR || Math.abs(z - p.getBlockZ()) > SHOW_NEAR) return;
        for (BoundingBox o : all) if (o != own && x > o.minX() && x < o.maxX() && z > o.minZ() && z < o.maxZ()) return;
        ServerLevel level = p.serverLevel();
        if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) return;
        level.sendParticles(p, color, true, x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 0.6, z + 0.5, 1, 0, 0, 0, 0);
    }
}
