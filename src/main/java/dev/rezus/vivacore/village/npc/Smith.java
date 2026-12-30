package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.journal.Journal;
import dev.rezus.vivacore.village.Builds;
import dev.rezus.vivacore.village.Elder;
import dev.rezus.vivacore.village.Marks;
import dev.rezus.vivacore.village.Plot;
import dev.rezus.vivacore.village.Village;
import dev.rezus.vivacore.village.VillageNetwork;
import dev.rezus.vivacore.zhiva.ZhivaStory;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Кузнец (заметки 36 и 37). Сидит один на поле за деревней ({@link SmithCamp}), староста показывает, в какую сторону идти. После первого разговора
 * перебирается в деревню и до кузни живёт гостем у костра. Просит кузню: колышки даёт сам, стройка идёт мимо общей очереди ({@link Builds#SMITHY}).
 * Открылась — работает и спит там, раздаёт игрокам листы ({@link SmithSheets}): какую вещь каждому сковать. Сам оружия пока не выдаёт — «ещё не
 * готово». Он житель (файл {@code smith.json}) с распорядком и бессмертием, но без просьб, подарков и переездов; места новичков не занимает.
 * Слова — {@code vivacore.smith.*}, пишет Писатель (docs/lore/blacksmith.md).
 */
public final class Smith {
    private Smith() {}

    public static final String ID = "smith";
    static final String KEY = "vivacore.smith.";
    /** Вопросы в окне: ключ кнопки — {@code vivacore.} и сам вопрос. */
    private static final String OPT = "smith.opt.";
    /** Кровать «рядом с кузней»: не дальше стольких блоков от участка. */
    private static final int BED_NEAR = 6;
    /** «Ещё не готово»: первые идут по порядку, с {@code LOOP} по {@code LINES} — потом по кругу. */
    private static final int LINES = 12, LOOP = 8;
    /** Сколько секунд после разговора ждёт, пока на него перестанут смотреть, и уходит в деревню всё равно. */
    private static final int LEAVES = 45;

    /** Что он ещё не договорил: игрок → следующие строки, по кнопке «Дальше». Закрыл окно — начнёт сначала. */
    private static final Map<UUID, Deque<String>> NEXT = new HashMap<>();
    /** Какая строка о стройке звучала последней. Только в памяти. */
    private static final Map<UUID, Integer> BUILD = new HashMap<>();
    private static int waited;
    /** Есть что выдавать по листам. Включит мод оружия; без него переключатель оператора не работает. */
    static boolean weapons;

    static void register(IEventBus bus) {
        bus.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % 20 == 0) tick(e.getServer());
        });
        bus.addListener((RegisterCommandsEvent e) -> SmithSheets.commands(e.getDispatcher()));
    }

    static void reset() {
        NEXT.clear();
        BUILD.clear();
        waited = 0;
        SmithCamp.reset();
    }

    // ---------------------------------------------------------------- где он

    static boolean enabled() {
        return ResidentConfig.get(ResidentConfig.ENABLED) && ResidentConfig.get(ResidentConfig.SMITH) && Residents.ids().contains(ID)
                && !ResidentConfig.get(ResidentConfig.DISABLED).contains(ID);
    }

    /** Перебрался в деревню. */
    static boolean joined(MinecraftServer server) {
        return ResidentConfig.get(ResidentConfig.SMITH) && SmithData.get(server).joined;
    }

    /** Этот житель — кузнец, и он ещё на стоянке за деревней (или договорил и вот-вот уйдёт). */
    static boolean camps(MinecraftServer server, String who) {
        if (!who.equals(ID) || !enabled()) return false;
        SmithData d = SmithData.get(server);
        return d.camp != null && (!d.joined || d.leaving);
    }

    /** Стоянка; null — не выбрана. */
    @Nullable
    static BlockPos camp(MinecraftServer server) {
        return SmithData.get(server).camp;
    }

    private static void tick(MinecraftServer server) {
        if (!enabled() || Village.point(server) == null) return;
        ServerLevel level = server.overworld();
        SmithData d = SmithData.get(server);
        if (!d.joined) SmithCamp.tick(level, d);
        else if (d.leaving) leave(level, d);
    }

    /** Поговорили: уходит в деревню, когда рядом никого, — облачком. Все ушли и стоянка выгрузилась — он уже в деревне. */
    static void leave(ServerLevel level, SmithData d) {
        ResidentData data = ResidentData.get(level.getServer());
        Resident r = Population.find(level, ID);
        waited++;
        if (r != null) {
            if (r.life().talking() || waited < LEAVES && level.getNearestPlayer(r, 16) != null) return;
            level.sendParticles(ParticleTypes.POOF, r.getX(), r.getY() + 0.8, r.getZ(), 20, 0.3, 0.5, 0.3, 0.02);
            r.discard();
        } else if (d.camp != null && level.isLoaded(d.camp) && waited < LEAVES) {
            return; // сущность ещё грузится
        }
        waited = 0;
        d.leaving = false;
        d.setDirty();
        data.entry(ID).uuid = null; // в деревне его поставит Population.settle; оставшийся в старом чанке — двойник, мир его не пустит
        data.setDirty();
    }

    /** Кузнеца ещё не нашли, и известно, где он сидит. */
    public static boolean sought(MinecraftServer server) {
        SmithData d = SmithData.get(server);
        return enabled() && !d.joined && (d.camp != null || SmithCamp.nowhere);
    }

    /** Слова старосты: слух и в какую сторону идти; места не нашлось — стучат, а где, не разобрать. */
    public static Component rumour(MinecraftServer server) {
        BlockPos camp = SmithData.get(server).camp, from = Elder.home(server) != null ? Elder.home(server) : Village.point(server);
        if (camp == null) return Component.translatable(KEY + "rumour.far");
        if (from == null) return Component.translatable(KEY + "rumour");
        double dx = camp.getX() - from.getX(), dz = camp.getZ() - from.getZ();
        int steps = Math.max(50, Mth.floor((Math.hypot(dx, dz) + 25) / 50) * 50);
        return Component.translatable(KEY + "rumour").append(" ").append(Component.translatable(KEY + "rumour.where", Component.translatable(KEY + "side." + side(dx, dz)), steps));
    }

    /** Сторона света: n, ne, e… Север — к меньшему z. */
    static String side(double dx, double dz) {
        String[] all = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
        return all[Math.floorMod(Math.round((float) (Mth.atan2(dx, -dz) / Mth.HALF_PI * 2)), 8)];
    }

    // ---------------------------------------------------------------- кровать

    /** Кровать для кузнеца: светло-серая внутри кузни или рядом с ней, ничья. null — нет. Своя — та же. */
    @Nullable
    public static BlockPos bed(ServerLevel level, BoundingBox box) {
        BlockPos c = box.getCenter();
        int r = Math.max(box.getXSpan(), box.getZSpan()) / 2 + BED_NEAR + 1;
        return level.getPoiManager().getInSquare(t -> t.is(PoiTypes.HOME), c, r, PoiManager.Occupancy.ANY).map(PoiRecord::getPos)
                .filter(p -> fits(level, box, p)).min(Comparator.<BlockPos>comparingInt(p -> box.isInside(p) ? 0 : 1).thenComparingDouble(p -> p.distSqr(c))).orElse(null);
    }

    private static boolean fits(ServerLevel level, BoundingBox box, BlockPos bed) {
        if (!level.isLoaded(bed) || !Population.isBed(level.getBlockState(bed))) return false;
        for (var e : ResidentData.get(level.getServer()).all.entrySet()) if (!e.getKey().equals(ID) && bed.equals(e.getValue().bed)) return false;
        if (box.isInside(bed)) return true;
        return box.inflatedBy(BED_NEAR).isInside(bed) && !Marks.village(level.getServer(), bed) && !PlayerHomes.covers(level, bed); // не в чужом доме
    }

    /** Можно ли ему спать здесь: только при открытой кузне. Домики новичков он не занимает. */
    static boolean mayTake(ServerLevel level, BlockPos bed) {
        Plot plot = Builds.smithyWorks(level.getServer()) ? Builds.smithy(level.getServer()) : null;
        return plot != null && fits(level, plot.box, bed);
    }

    // ---------------------------------------------------------------- разговор

    /** ПКМ по кузнецу. */
    static void open(ServerPlayer p, Resident r) {
        NEXT.remove(p.getUUID());
        send(p, r, hello(p));
    }

    /** Выбор в окне. */
    static void ask(ServerPlayer p, Resident r, String option) {
        if (!option.startsWith(OPT) || !options(p).contains(option)) return;
        Component line = answer(p, option.substring(OPT.length()));
        if (line != null) send(p, r, line);
    }

    static void send(ServerPlayer p, Resident r, Component line) {
        VillageNetwork.residentTalk(p, r.getId(), ID, r.getDisplayName(), line, options(p));
    }

    static Component say(String what) {
        return Component.translatable(KEY + what);
    }

    /** Первая фраза. Меняет запись: кто знаком, какая строка «ещё не готово» звучала. */
    static Component hello(ServerPlayer p) {
        MinecraftServer server = p.server;
        SmithData d = SmithData.get(server);
        boolean works = Builds.smithyWorks(server), first = d.met.add(p.getUUID());
        if (first) {
            d.setDirty();
            ZhivaStory.smith(p, "smith.met");
            if (!d.joined) join(server, d);
        }
        SmithData.Sheet s = d.sheets.get(p.getUUID());
        if (works && s == null) { // кузня стоит, а своей вещи этот игрок ещё не просил: рассказ целиком, по «Дальше»
            List<String> tell = new ArrayList<>();
            if (first) tell.add("meet");
            tell.add("done");
            if (d.closed) tell.add("idea.closed");
            else tell.addAll(List.of("idea.ask", "idea.rule", "idea.flaw"));
            return tell(p, tell);
        }
        if (first) return say("meet");
        if (!works) return building(p);
        if (!s.given) return waiting(p, d, s);
        return say(d.ready && weapons ? "ready" : "not_yet." + notYet(server, d, s));
    }

    /** Первый разговор: с этой минуты он деревенский. Уйдёт, когда договорят ({@link #leave}). */
    private static void join(MinecraftServer server, SmithData d) {
        d.joined = true;
        d.leaving = d.camp != null;
        d.setDirty();
        waited = 0;
        for (ServerPlayer all : server.getPlayerList().getPlayers()) all.sendSystemMessage(say("joined"));
        dev.rezus.vivacore.VivaCore.LOGGER.info("Viva Core: кузнеца нашли, он перебирается в деревню");
    }

    private static Component building(ServerPlayer p) {
        Plot plot = Builds.smithy(p.server);
        if (plot == null) return say("build.wait");
        if (Builds.smithyStands(p.server)) return say("build.stalled");
        return say("build." + ((BUILD.merge(p.getUUID(), 1, Integer::sum) - 1) % 6 + 1));
    }

    /** Лист у игрока, но ещё не отдан: дописан — берёт сам; потерян — даёт другой; нет — напоминает. */
    private static Component waiting(ServerPlayer p, SmithData d, SmithData.Sheet s) {
        if (d.closed) return say("idea.closed");
        if (s.empty().isEmpty()) return SmithSheets.hand(p, d, s);
        if (!SmithSheets.has(p)) {
            SmithSheets.give(p);
            return say("sheet.lost");
        }
        d.setDirty();
        return say("remind." + (s.reminded++ % 3 + 1));
    }

    /** Новая строка — не чаще раза в игровой день: до этого повторяет последнюю. */
    static int notYet(MinecraftServer server, SmithData d, SmithData.Sheet s) {
        long day = server.overworld().getDayTime() / 24000L;
        if (s.told == 0 || day != s.day) {
            s.told = s.told < LINES ? s.told + 1 : LOOP;
            s.day = day;
            d.setDirty();
        }
        return s.told;
    }

    /** Начать рассказ: первая строка сразу, остальные — по «Дальше». */
    private static Component tell(ServerPlayer p, List<String> lines) {
        NEXT.put(p.getUUID(), new ArrayDeque<>(lines));
        return next(p);
    }

    @Nullable
    private static Component next(ServerPlayer p) {
        Deque<String> left = NEXT.get(p.getUUID());
        String what = left == null ? null : left.poll();
        if (left != null && left.isEmpty()) NEXT.remove(p.getUUID());
        if (what == null) return null;
        switch (what) { // за словами — дело
            case "ask.where" -> Builds.smithyStakes(p);
            case "idea.rule" -> Journal.entries().stream().filter(e -> e.id().equals("smith_1")).findFirst().ifPresent(e -> Journal.open(p, e));
            case "idea.flaw" -> SmithSheets.first(p);
            default -> { }
        }
        return say(what);
    }

    static List<String> options(ServerPlayer p) {
        if (NEXT.containsKey(p.getUUID())) return List.of(OPT + "next");
        SmithData.Sheet s = SmithData.get(p.server).sheets.get(p.getUUID());
        boolean works = Builds.smithyWorks(p.server);
        List<String> out = new ArrayList<>(List.of(OPT + "from", OPT + "why"));
        if (Builds.smithy(p.server) == null) out.add(OPT + "help");
        if (Builds.smithyCallable(p.server)) out.add(OPT + "ready"); // и у открытой: строитель вернул «почти» — позвать снова
        if (Builds.smithyCancellable(p)) out.add(OPT + "cancel");
        if (works && s != null) out.addAll(List.of(OPT + "when", OPT + "strong"));
        if (works && s != null && s.given) out.add(OPT + "rewrite");
        return out;
    }

    @Nullable
    static Component answer(ServerPlayer p, String option) {
        return switch (option) {
            case "next" -> next(p);
            case "from", "why", "when", "strong" -> say(option);
            case "help" -> tell(p, List.of("ask", "ask.pay", "ask.where"));
            case "ready" -> Builds.smithyReady(p);
            case "cancel" -> Builds.smithyCancel(p);
            case "rewrite" -> {
                if (SmithData.get(p.server).closed) yield say("idea.locked");
                SmithSheets.show(p);
                yield null; // вместо разговора — лист
            }
            default -> null;
        };
    }
}
