package dev.rezus.vivacore.project;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.companion.CatReactions;
import dev.rezus.vivacore.knowledge.StageTrial;
import dev.rezus.vivacore.shop.Coins;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.stage.Stages;
import dev.rezus.vivacore.zhiva.ZhivaCloseness;
import dev.rezus.vivacore.zhiva.ZhivaVoice;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Общий проект «Пусковой комплекс» (задача 23, п. 6; заметка «20 Геймплей», п. 2). Фазы и требования — {@code project.needs}
 * в конфиге, прогресс — {@link ProjectData}. Сдают руками с экрана терминала или автоматикой через него
 * ({@link ProjectTerminalBlock}). Когда собраны все фазы, игрок нажимает «Пуск». Периодических проверок нет.
 * Номеров в «09 Тесты» нет — {@code ProjectGameTests}.
 */
public final class Project {
    private Project() {}

    public static final int STAGE = 4;
    private static final double REACH = 8;

    /** Что даёт завершение: STAGE — открыть стадию 5; PART — вместе со знаниями стадии 4; NONE — только праздник. */
    public enum Mode { STAGE, PART, NONE }

    /** Требование: предмет или #тег. */
    public record Need(String phase, String item, int count) {
        @Nullable
        public static Need parse(String line) {
            String[] p = line.split("\\|");
            try {
                return p.length == 3 && Integer.parseInt(p[2].trim()) > 0 && p[0].trim().matches("[a-z0-9_]+")
                        ? new Need(p[0].trim(), p[1].trim(), Integer.parseInt(p[2].trim())) : null;
            } catch (NumberFormatException e) {
                return null;
            }
        }

        public boolean wants(ItemStack s) {
            if (s.isEmpty() || s.isDamaged()) return false;
            ResourceLocation id = ResourceLocation.tryParse(item.startsWith("#") ? item.substring(1) : item);
            if (id == null) return false;
            return item.startsWith("#") ? s.is(TagKey.create(Registries.ITEM, id)) : BuiltInRegistries.ITEM.getKey(s.getItem()).equals(id);
        }

        boolean exists() {
            return BuiltInRegistries.ITEM.stream().anyMatch(i -> wants(new ItemStack(i)));
        }
    }

    private static final Map<UUID, BlockPos> DESKS = new HashMap<>();
    private static List<? extends String> source;
    private static Map<String, List<Need>> phases = Map.of();

    public static void register(IEventBus bus) {
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> DESKS.remove(e.getEntity().getUUID()));
    }

    /** Фазы по порядку строк конфига. Предмета нет в игре (мод убран) — строка пропускается, иначе фазу не закончить. */
    public static Map<String, List<Need>> phases() {
        List<? extends String> s = VivaConfig.projectNeeds();
        if (s != source) {
            Map<String, List<Need>> m = new LinkedHashMap<>();
            for (String line : s) {
                Need n = Need.parse(line);
                if (n == null || !n.exists()) VivaCore.LOGGER.warn("Viva Core: Пусковой комплекс — строка пропущена: {}", line);
                else m.computeIfAbsent(n.phase(), k -> new ArrayList<>()).add(n);
            }
            phases = m;
            source = s;
        }
        return phases;
    }

    /** Идёт ли сбор: стадия 4 наступила, пуска ещё не было. */
    public static boolean open(MinecraftServer server) {
        return VivaConfig.projectEnabled() && ServerStage.get(server) >= STAGE && !ProjectData.get(server).launched;
    }

    /** Комплекс достроен: все фазы собраны (или пуск уже был). Проект выключен — ждать его никому не надо. */
    public static boolean ready(MinecraftServer server) {
        ProjectData d = ProjectData.get(server);
        return !VivaConfig.projectEnabled() || d.launched || current(d) == null;
    }

    static boolean done(ProjectData d, String phase) {
        return phases().get(phase).stream().allMatch(n -> d.have(n) >= n.count());
    }

    /** Текущая фаза; null — всё собрано, можно пускать. */
    @Nullable
    static String current(ProjectData d) {
        for (String p : phases().keySet()) if (!done(d, p)) return p;
        return null;
    }

    /** Строка текущей фазы, которой подходит предмет. */
    @Nullable
    static Need wanted(MinecraftServer server, ItemStack s) {
        if (!open(server)) return null;
        ProjectData d = ProjectData.get(server);
        String phase = current(d);
        if (phase == null) return null;
        for (Need n : phases().get(phase)) if (d.have(n) < n.count() && n.wants(s)) return n;
        return null;
    }

    /**
     * Принять до {@code amount} штук. Вклад считается долей строки (тысячные): одно сердце дракона из одного — столько же,
     * сколько все 512 слитков.
     *
     * @param p кто сдал; null — автоматика
     * @return сколько принято
     */
    static int give(MinecraftServer server, Need n, int amount, @Nullable ServerPlayer p) {
        ProjectData d = ProjectData.get(server);
        int take = Math.min(amount, n.count() - d.have(n));
        if (take <= 0) return 0;
        String phase = current(d);
        int before = share(d.have(n), n);
        d.add(n, take);
        int permille = share(d.have(n), n) - before;
        if (p == null) d.automatic += permille;
        else credit(p, d.person(p), permille);
        d.setDirty();
        if (done(d, phase)) phaseDone(server, phase);
        return take;
    }

    private static int share(int have, Need n) {
        return (int) (1000L * have / n.count());
    }

    /** Близость с Живой и монеты за вклад: за целую строку — {@code bondPerLine} и {@code coinsPerLine}, монеты — с дневным лимитом. */
    private static void credit(ServerPlayer p, ProjectData.Person who, int permille) {
        int was = who.permille;
        who.permille += permille;
        int bond = steps(who.permille, VivaConfig.projectBondPerLine()) - steps(was, VivaConfig.projectBondPerLine());
        if (bond > 0) ZhivaCloseness.add(p, bond);
        long day = p.server.overworld().getDayTime() / 24000L;
        if (who.day != day) {
            who.day = day;
            who.coins = 0;
        }
        int coins = steps(who.permille, VivaConfig.projectCoinsPerLine()) - steps(was, VivaConfig.projectCoinsPerLine());
        coins = Math.min(coins, VivaConfig.projectDailyCoins() - who.coins);
        if (coins > 0 && Coins.give(p, coins)) {
            who.coins += coins;
            p.sendSystemMessage(Component.translatable("vivacore.project.coins", coins));
        }
    }

    private static int steps(int permille, int perLine) {
        return (int) ((long) permille * perLine / 1000);
    }

    private static void phaseDone(MinecraftServer server, String phase) {
        boolean last = current(ProjectData.get(server)) == null;
        server.getPlayerList().broadcastSystemMessage(Component.translatable("vivacore.project.phase_done", Component.translatable("vivacore.project.phase." + phase)), false);
        if (last) server.getPlayerList().broadcastSystemMessage(Component.translatable("vivacore.project.ready"), false);
        tell(server, phase);
    }

    private static void tell(MinecraftServer server, String key) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ZhivaVoice.dialog(p, "happy", "vivacore.project.zhiva." + key);
            CatReactions.project(p, key);
            p.playNotifySound(SoundEvents.BEACON_POWER_SELECT, SoundSource.MASTER, 1f, 1f);
        }
    }

    // ---------------------------------------------------------------- пуск

    /** «Пуск»: все фазы собраны. @return true — пуск состоялся */
    static boolean launch(MinecraftServer server, @Nullable ServerPlayer who) {
        ProjectData d = ProjectData.get(server);
        if (!open(server) || current(d) != null) return false;
        d.launched = true;
        d.setDirty();
        server.getPlayerList().broadcastSystemMessage(Component.translatable(who == null ? "vivacore.project.launched" : "vivacore.project.launched.by",
                who == null ? Component.empty() : who.getDisplayName()), false);
        tell(server, "start");
        if (d.terminal != null && server.overworld().isLoaded(d.terminal)) fireworks(server.overworld(), d.terminal);
        if (VivaConfig.projectMode() == Mode.STAGE) openNext(server);
        else if (VivaConfig.projectMode() == Mode.PART && !advanceIfReady(server) && ServerStage.get(server) == STAGE) {
            server.getPlayerList().broadcastSystemMessage(Component.translatable("vivacore.project.knowledge_left", StageTrial.percent(server, STAGE),
                    VivaConfig.knowledgeTrialPercent(STAGE)), false);
        }
        return true;
    }

    /** Пусковой комплекс запущен. */
    public static boolean launched(MinecraftServer server) {
        return ProjectData.get(server).launched;
    }

    /** PART: до пуска стадию 5 не откроет и knowledge.autoAdvanceStages с четвёркой. */
    public static boolean holds(MinecraftServer server, int stage) {
        return stage == STAGE && VivaConfig.projectEnabled() && VivaConfig.projectMode() == Mode.PART && !ProjectData.get(server).launched;
    }

    private static void openNext(MinecraftServer server) {
        if (ServerStage.get(server) != STAGE) return;
        ServerStage.set(server, STAGE + 1);
        server.getPlayerList().broadcastSystemMessage(Component.translatable("vivacore.project.stage", Stages.title(STAGE + 1)), false);
    }

    /** Режим PART: пуск был и порог знаний стадии 4 пройден. Зовётся после пуска и после каждого нового знания. */
    public static boolean advanceIfReady(MinecraftServer server) {
        if (VivaConfig.projectMode() != Mode.PART || ServerStage.get(server) != STAGE || !ProjectData.get(server).launched
                || !StageTrial.isReady(server, STAGE)) return false;
        openNext(server);
        return true;
    }

    public static void fireworks(ServerLevel level, BlockPos at) {
        var r = level.random;
        for (int i = 0; i < 12; i++) {
            ItemStack s = new ItemStack(Items.FIREWORK_ROCKET);
            s.set(DataComponents.FIREWORKS, new Fireworks(1 + r.nextInt(2), List.of(new FireworkExplosion(
                    i % 3 == 0 ? FireworkExplosion.Shape.STAR : FireworkExplosion.Shape.LARGE_BALL,
                    IntList.of(r.nextBoolean() ? 0x41E0D8 : 0xF0C860), IntList.of(0xFFFFFF), true, true))));
            double x = at.getX() + r.nextDouble() * 16 - 8, z = at.getZ() + r.nextDouble() * 16 - 8;
            // над крышами: ракета, взорвавшаяся в комнате, ранит всех рядом
            int roof = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, net.minecraft.util.Mth.floor(x), net.minecraft.util.Mth.floor(z));
            level.addFreshEntity(new FireworkRocketEntity(level, x, Math.max(at.getY() + 2, roof + 1), z, s));
        }
    }

    // ---------------------------------------------------------------- экран

    static void show(ServerPlayer p, BlockPos pos) {
        ProjectData d = ProjectData.get(p.server);
        if (p.level().dimension() == Level.OVERWORLD && !pos.equals(d.terminal)) {
            d.terminal = pos.immutable();
            d.setDirty();
        }
        DESKS.put(p.getUUID(), pos);
        PacketDistributor.sendToPlayer(p, state(p));
    }

    static ProjectNetwork.State state(ServerPlayer p) {
        ProjectData d = ProjectData.get(p.server);
        List<ProjectNetwork.Phase> list = new ArrayList<>();
        int lines = 0;
        for (var e : phases().entrySet()) {
            List<ProjectNetwork.Row> rows = new ArrayList<>();
            for (Need n : e.getValue()) {
                lines++;
                rows.add(new ProjectNetwork.Row(n.item(), d.have(n), n.count(), carried(p, n)));
            }
            list.add(new ProjectNetwork.Phase(e.getKey(), rows));
        }
        List<ProjectNetwork.Who> people = new ArrayList<>();
        int total = Math.max(1, lines * 1000);
        d.people.values().stream().sorted(java.util.Comparator.comparingInt((ProjectData.Person x) -> -x.permille)).limit(8)
                .forEach(x -> people.add(new ProjectNetwork.Who(x.name, x.permille * 1000 / total)));
        if (d.automatic > 0) people.add(new ProjectNetwork.Who("", d.automatic * 1000 / total));
        String now = current(d);
        int status = d.launched ? ProjectNetwork.LAUNCHED : !open(p.server) ? ProjectNetwork.EARLY : now == null ? ProjectNetwork.READY : ProjectNetwork.OPEN;
        return new ProjectNetwork.State(status, now == null ? "" : now, list, people);
    }

    /** Для Летописи: текущая фаза и только то, чего в ней не хватает. Следующие фазы не называем. */
    public static ProjectNetwork.Phase left(MinecraftServer server) {
        if (!open(server)) return ProjectNetwork.NONE;
        ProjectData d = ProjectData.get(server);
        String phase = current(d);
        if (phase == null) return new ProjectNetwork.Phase(ProjectNetwork.START, List.of());
        return new ProjectNetwork.Phase(phase, phases().get(phase).stream().filter(n -> d.have(n) < n.count())
                .map(n -> new ProjectNetwork.Row(n.item(), d.have(n), n.count(), 0)).toList());
    }

    private static int carried(ServerPlayer p, Need n) {
        int c = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (n.wants(inv.getItem(i))) c += inv.getItem(i).getCount();
        return c;
    }

    /** Кнопка экрана: предмет строки или «start». */
    static void act(ServerPlayer p, String what) {
        BlockPos desk = DESKS.get(p.getUUID());
        if (desk == null || p.position().distanceTo(desk.getCenter()) > REACH) return;
        if (what.equals(ProjectNetwork.START)) launch(p.server, p);
        else handIn(p, what);
        PacketDistributor.sendToPlayer(p, state(p));
    }

    /** Сдать из инвентаря всё, что подходит строке текущей фазы. */
    static int handIn(ServerPlayer p, String item) {
        ProjectData d = ProjectData.get(p.server);
        String phase = open(p.server) ? current(d) : null;
        if (phase == null) return 0;
        for (Need n : phases().get(phase)) {
            if (!n.item().equals(item)) continue;
            int left = Math.min(carried(p, n), n.count() - d.have(n)), total = left;
            if (total <= 0) return 0;
            Inventory inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
                ItemStack s = inv.getItem(i);
                if (!n.wants(s)) continue;
                int take = Math.min(left, s.getCount());
                s.shrink(take);
                left -= take;
            }
            return give(p.server, n, total, p);
        }
        return 0;
    }
}
