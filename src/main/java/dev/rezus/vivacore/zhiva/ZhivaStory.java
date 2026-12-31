package dev.rezus.vivacore.zhiva;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.events.EventData;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.Structures;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Жива говорит с первой минуты (docs/lore/new-texts.md, А и В): первые реплики, стадии, конец ОРИОНа и Нексуса — по одному
 * разу на игрока; возвращение, усталость и тишина — иногда. Близость для них не нужна; без импланта (REMOVED) молчит, и
 * реплика ждёт. Раз в секунду на игрока, за раз — не больше одной реплики, потом пауза {@code zhivaStory.gapSeconds}.
 * Номеров в «09 Тесты» нет — {@code ZhivaStoryGameTests}.
 */
public final class ZhivaStory {
    private ZhivaStory() {}

    /** Отметка «этого игрока уже видели»: что случилось до первого входа — для него не новость. */
    private static final String MET = "met";

    /** Нынешний заход: сколько секунд молчать; сколько без сна и еды; что сказать через N секунд. */
    static final class Session {
        int wait = 5, awake;
        /** Сколько секунд до следующей реплики о небе. */
        int space = VivaConfig.zhivaSpaceGapSeconds();
        final Map<String, Integer> due = new LinkedHashMap<>();
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % 20 == 0) for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) tick(p);
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)) login(p, System.currentTimeMillis());
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            SESSIONS.remove(e.getEntity().getUUID());
            if (e.getEntity() instanceof ServerPlayer p) remember(p, memory(p).withSeen(System.currentTimeMillis()));
        });
        bus.addListener((PlayerEvent.PlayerRespawnEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !e.isEndConquered()) respawned(p);
        });
        bus.addListener((PlayerWakeUpEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.isSleepingLongEnough()) slept(p);
        });
        bus.addListener((LivingEntityUseItemEvent.Finish e) -> {
            if (e.getEntity() instanceof ServerPlayer p && e.getItem().has(DataComponents.FOOD)) session(p).awake = 0;
        });
        bus.addListener((ServerStoppedEvent e) -> SESSIONS.clear());
    }

    static Session session(ServerPlayer p) {
        return SESSIONS.computeIfAbsent(p.getUUID(), id -> new Session());
    }

    static ZhivaMemory memory(ServerPlayer p) {
        return p.getData(VivaRegistries.ZHIVA_MEMORY);
    }

    private static void remember(ServerPlayer p, ZhivaMemory m) {
        p.setData(VivaRegistries.ZHIVA_MEMORY, m);
    }

    /** Отметить, что было впервые (и не только у Живы). @return false — уже было */
    public static boolean first(ServerPlayer p, String key) {
        ZhivaMemory m = memory(p);
        if (m.said().contains(key)) return false;
        remember(p, m.with(key));
        return true;
    }

    /** Реплика один раз за всю игру. Не прозвучала (нет импланта) — не считается сказанной. @return прозвучала ли */
    public static boolean once(ServerPlayer p, String occasion, String key, Object... args) {
        return !memory(p).said().contains(key) && ZhivaVoice.dialog(p, occasion, "vivacore.zhiva." + key, args) && first(p, key);
    }

    // ---------------------------------------------------------------- поводы

    static void login(ServerPlayer p, long now) {
        SESSIONS.remove(p.getUUID());
        ZhivaMemory m = memory(p);
        if (m.lastSeen() > 0 && now - m.lastSeen() >= VivaConfig.zhivaBackDays() * 86_400_000L) session(p).due.put("back", 5);
        remember(p, m.withSeen(now));
    }

    static void respawned(ServerPlayer p) {
        session(p).awake = 0;
        // «вещи при тебе» — только если это правда
        if (p.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) session(p).due.put("first.death", 3);
    }

    static void slept(ServerPlayer p) {
        session(p).awake = 0;
        session(p).due.put("first.house", 2);
    }

    /** Впервые на планете. */
    public static void landed(ServerPlayer p, String planet) {
        session(p).due.put(planet + ".arrive", 6);
    }

    /** Первый разговор со старостой. */
    public static void metElder(ServerPlayer p) {
        session(p).due.put("first.village", 2);
    }

    /** Кузнец: встреча ({@code smith.met}) и лист с идеей ({@code smith.idea}). */
    public static void smith(ServerPlayer p, String key) {
        session(p).due.put(key, 4);
    }

    /** Раз в секунду. */
    static void tick(ServerPlayer p) {
        if (p.isSpectator() || !p.isAlive() || dev.rezus.vivacore.builder.Builder.is(p)) return;
        Session s = session(p);
        s.awake++;
        if (s.space > 0) s.space--;
        s.due.replaceAll((k, left) -> Math.max(0, left - 1));
        if (first(p, MET)) arrived(p);
        recheck(p);
        if (s.wait > 0) {
            s.wait--;
            return;
        }
        if (!ZhivaCloseness.present(p)) return;
        String key = next(p, s);
        if (key == null) return;
        boolean again = key.equals("back") || key.equals("long_work") || key.equals("quiet");
        boolean said = again ? ZhivaVoice.dialog(p, occasion(key), "vivacore.zhiva." + key)
                : early(p, key) ? ZhivaVoice.dialog(p, occasion(key), "vivacore.zhiva." + key + ".again") && first(p, key) : once(p, occasion(key), key);
        s.due.remove(key);
        if (key.equals("long_work")) s.awake = 0;
        if (key.startsWith("space.")) s.space = VivaConfig.zhivaSpaceGapSeconds();
        if (key.equals("quiet")) remember(p, memory(p).withQuietDay(ZhivaCloseness.day(p.server)));
        if (said) s.wait = VivaConfig.zhivaGapSeconds();
    }

    /** Первая секунда игрока с этим модом: прошлое — не новость, а тому, кто давно играет, не говорят «тише, не вставай». */
    private static void arrived(ServerPlayer p) {
        ZhivaMemory m = memory(p).withQuietDay(ZhivaCloseness.day(p.server)).with(DEFENDED);
        for (int i = 2; i <= ServerStage.get(p.server); i++) m = m.with("stage." + i);
        if (Orion.isProgramCancelled(p.server)) m = m.with("orion.cancelled");
        if (Structures.nexusDestroyed(p.server)) m = m.with("nexus.destroyed");
        if (dev.rezus.vivacore.zones.Nexus.saved(p.server)) m = m.with("finale.earth");
        for (String k : dev.rezus.vivacore.events.Defence.past(p.server)) m = m.with(k);
        if (played(p) >= VivaConfig.zhivaNameMinutes()) m = m.with("first.wake").with("first.outside");
        remember(p, m);
    }

    /** Память игрока проверена новой версией ({@link #recheck}). */
    private static final String DEFENDED = "defence.words";
    /** О победе сказали рано: Жива, староста, запись Летописи (её отметка живёт до настоящего конца). */
    private static final String PEACE = "peace.early", ELDER = "elder.early", ENTRY = "finale.early";

    /**
     * До финала обороны война кончалась сразу после кода и Прото-разума. Там, где это уже объявили, она теперь идёт дальше, и слова
     * о победе должны прозвучать ещё раз, в настоящем конце: Жива, староста и строка о записи Летописи (docs/lore/finale-return.md).
     * Раз на игрока, в том числе
     * для того, кто пропустил всю оборону. Полученное не трогаем: запись, веха и награда квеста остаются.
     */
    public static void recheck(ServerPlayer p) {
        if (!first(p, DEFENDED)) return;
        if (!VivaConfig.defenceEnabled() || !Orion.isProgramCancelled(p.server)) return;
        ZhivaMemory m = memory(p);
        boolean told = dev.rezus.vivacore.journal.Journal.has(p, dev.rezus.vivacore.journal.Journal.FINALE);
        boolean zhiva = m.said().contains("finale.earth"), elder = m.said().contains("elder.finale");
        if (!told && !zhiva && !elder) return;
        m = m.without("finale.earth", "elder.finale");
        if (told) m = m.with(ENTRY);
        if (zhiva) m = m.with(PEACE);
        if (elder) m = m.with(ELDER);
        remember(p, m);
        dev.rezus.vivacore.VivaCore.LOGGER.info("Viva Core: {} уже слышал о конце войны — в настоящем конце услышит снова", p.getScoreboardName());
    }

    /** Победа настоящая: игроку, которому запись открыли раньше срока, напомнить о ней — один раз. */
    public static boolean earlyFinale(ServerPlayer p) {
        ZhivaMemory m = memory(p);
        if (!m.said().contains(ENTRY)) return false;
        remember(p, m.without(ENTRY));
        return true;
    }

    /** Жива уже говорила этому игроку, что всё кончилось: предчувствие и второй конец — другими словами. */
    private static boolean early(ServerPlayer p, String key) {
        return (key.equals("defence.omen") || key.equals("finale.earth")) && memory(p).said().contains(PEACE);
    }

    /** То же про старосту. */
    public static boolean elderEarly(ServerPlayer p) {
        return memory(p).said().contains(ELDER);
    }

    private static int played(ServerPlayer p) {
        return p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) / 1200;
    }

    /** Что сказать сейчас; null — нечего. Порядок — важность. */
    @Nullable
    static String next(ServerPlayer p, Session s) {
        MinecraftServer server = p.server;
        var said = memory(p).said();
        if (!said.contains("first.wake")) return "first.wake";
        for (var e : s.due.entrySet()) if (e.getValue() <= 0 && !said.contains(e.getKey())) return e.getKey();
        String stage = "stage." + ServerStage.get(server);
        if (ServerStage.get(server) > 1 && !said.contains(stage)) return stage;
        if (!said.contains("orion.cancelled") && Orion.isProgramCancelled(server)) return "orion.cancelled";
        String defence = dev.rezus.vivacore.events.Defence.zhivaLine(server, said);
        if (defence != null) return defence;
        if (!said.contains("nexus.destroyed") && Structures.nexusDestroyed(server)) return "nexus.destroyed";
        if (!said.contains("finale.earth") && dev.rezus.vivacore.zones.Nexus.saved(server)) return "finale.earth";
        String planet = dev.rezus.vivacore.planets.Planets.zhivaLine(p, said);
        if (planet != null) return planet;
        if (dev.rezus.vivacore.planets.Planets.enabled() && said.contains("stage.5") && s.space <= 0) for (String k : SPACE) if (!said.contains(k)) return k;
        boolean outside = p.level().dimension() == Level.OVERWORLD && p.level().canSeeSky(p.blockPosition());
        long time = server.overworld().getDayTime() % 24000L;
        if (outside && !said.contains("first.outside")) return "first.outside";
        if (outside && time >= 12500 && time < 14500 && !said.contains("first.night")) return "first.night";
        if (!said.contains("first.name") && played(p) >= VivaConfig.zhivaNameMinutes()) return "first.name";
        if (!said.contains("first.friend") && friendNear(p)) return "first.friend";
        if (s.awake >= VivaConfig.zhivaWorkHours() * 3600) return "long_work";
        if (time >= 11500 && time < 13500 && Math.abs(ZhivaCloseness.day(server) - memory(p).quietDay()) >= VivaConfig.zhivaQuietDays() && calmHome(p)) return "quiet";
        return null;
    }

    /** После пуска: что за сигнал, зачем туда и с чего начать — по одной, с перерывом. */
    private static final java.util.List<String> SPACE = java.util.List.of("space.signal", "space.why", "space.moon", "space.pets");

    private static boolean friendNear(ServerPlayer p) {
        double r = VivaConfig.zhivaFriendRadius();
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
            if (o != p && o.level() == p.level() && !o.isSpectator() && o.distanceToSqr(p) <= r * r) return true;
        }
        return false;
    }

    /** Игрок у своей кровати, дождя и событий нет. */
    private static boolean calmHome(ServerPlayer p) {
        double r = VivaConfig.zhivaHomeRadius();
        return p.getRespawnPosition() != null && p.level().dimension() == p.getRespawnDimension()
                && p.getRespawnPosition().distToCenterSqr(p.position()) <= r * r
                && !p.level().isRaining() && EventData.get(p.server).events().isEmpty();
    }

    /** Повод лица Живы для сюжетной фразы. Тест — ZhivaStoryGameTests.zhivaFacesMatchWords (номера в «09 Тесты» нет). */
    static String occasion(String key) {
        String defence = dev.rezus.vivacore.events.Defence.occasion(key);
        if (defence != null) return defence;
        return switch (key) {
            case "first.outside", "first.friend", "stage.2", "stage.5" -> "happy";
            case "first.house", "first.village", "back", "quiet", "stage.3", "nexus.destroyed", "finale.earth", "moon.clean", "moon.home", "mars.clean", "mars.home", "mercury.clean", "mercury.home", "venus.clean", "venus.home", "smith.met", "smith.idea" -> "warm";
            case "first.night", "first.death", "long_work", "orion.cancelled", "space.moon", "space.pets", "moon.arrive", "mars.arrive", "mercury.arrive", "venus.arrive" -> "care";
            case "stage.4", "space.signal", "space.why" -> "worried";
            default -> "neutral";
        };
    }
}
