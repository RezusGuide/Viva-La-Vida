package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.ArmyEntities;
import dev.rezus.vivacore.army.Factions;
import dev.rezus.vivacore.army.MachineType;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.journal.Journal;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.structures.Structures;
import dev.rezus.vivacore.zones.Nexus;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Финал обороны Земли ({@link Defence}): порядок, ожидание игроков, память, слова. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DefenceGameTests {
    private DefenceGameTests() {}

    private static final String BATCH = "defence";

    private static void with(GameTestHelper h, Runnable body) {
        MinecraftServer server = h.getLevel().getServer();
        EventManager.stop(server, null);
        Orion.reset(server);
        Structures.resetForTests(server);
        Defence.reset(server);
        try {
            body.run();
        } finally {
            Defence.reset(server);
            EventManager.stop(server, null);
            Orion.reset(server);
            Structures.resetForTests(server);
        }
        h.succeed();
    }

    /** Прожить отсчёт шага. */
    private static void wait(MinecraftServer server) {
        for (int n = DefenceData.get(server).left; n > 0; n--) Defence.run(server, 1);
    }

    /** Больные машины без игроков в тесте сами не начнутся: заводим ивент так же, как цепочка. */
    private static ActiveEvent mechs(MinecraftServer server, int need) {
        CompoundTag data = new CompoundTag();
        data.putBoolean(Defence.DEFENCE, true);
        data.putInt(DefenceEvent.NEED, need);
        ActiveEvent e = EventManager.start(server, EventKind.DEFENCE, EventText.DAY, data).event();
        DefenceData.get(server).event = e.id();
        return e;
    }

    private static ActiveEvent nuke(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        CompoundTag data = new CompoundTag();
        data.putBoolean(Defence.DEFENCE, true);
        ActiveEvent e = NukeEvent.start(server, "viva_test", h.absolutePos(BlockPos.ZERO).offset(0, 0, 9000), VivaConfig.defenceNukeDays(), 0, data).event();
        DefenceData.get(server).event = e.id();
        return e;
    }

    private static ActiveEvent current(MinecraftServer server) {
        return EventData.get(server).byId(DefenceData.get(server).event);
    }

    /** Код → машины → титан → вертолёт → ракета → конец: каждый шаг после победы в прошлом, мир — только в конце. */
    @GameTest(template = "empty", batch = BATCH)
    public static void chainInOrder(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            DefenceData d = DefenceData.get(server);
            Defence.run(server, 1);
            h.assertTrue(d.step == Defence.Step.NONE, "код не введён — тихо");
            Structures.setNexusDestroyed(server, true);
            Orion.cancel(server, "test");
            Defence.run(server, 0);
            h.assertTrue(d.step == Defence.Step.NONE, "без игроков не начинается");
            Defence.run(server, 1);
            int start = VivaConfig.defenceStartMinutes() * 1200;
            h.assertTrue(d.step == Defence.Step.MECHS && d.left == start - 1, "код введён — отсчёт до машин: " + d.left);
            for (int i = 0; i < 50; i++) Defence.run(server, 0);
            h.assertTrue(d.left == start - 1, "без игроков время стоит");
            wait(server);
            h.assertTrue(d.left == 0 && d.event == 0, "срок вышел");

            h.assertTrue(!Defence.fighting(server), "до первых машин боя нет");
            ActiveEvent e = mechs(server, 2);
            h.assertTrue(Defence.fighting(server), "машины здесь — бой");
            h.assertTrue(e.kind().logic.hudRemaining(e) == 2, "на плашке — сколько машин осталось");
            EventManager.advance(server, 50 * EventText.DAY);
            h.assertTrue(current(server) == e, "машины сами не уходят");
            for (int i = 0; i < 2; i++) {
                OrionMachine m = h.spawn(ArmyEntities.type(MachineType.INFANTRY_LIGHT_INFECTED), new BlockPos(1 + i, 1, 1));
                m.getPersistentData().putInt(DefenceEvent.TAG, e.id());
                h.assertTrue(d.step == Defence.Step.MECHS, "ещё не все");
                m.kill();
                m.discard();
            }
            h.assertTrue(d.step == Defence.Step.TITAN && d.left == VivaConfig.defenceTitanMinutes() * 1200, "машины разбиты — отсчёт до титана");
            h.assertTrue(!Defence.fighting(server), "между шагами боя нет");
            wait(server);
            Defence.begin(server, d);
            ActiveEvent titan = current(server);
            h.assertTrue(titan != null && titan.data().getString(BossHuntEvent.TYPE).equals("mech_titan"), "титан пришёл");
            h.assertTrue(Defence.fighting(server), "титан здесь — бой");
            h.assertTrue(titan.kind().logic.hudRemaining(titan) < 0, "срока на плашке нет");
            EventManager.advance(server, 50 * EventText.DAY);
            h.assertTrue(current(server) == titan, "титан сам не уходит");
            d.go(Defence.Step.TITAN, 0);
            Defence.begin(server, d);
            h.assertTrue(current(server) == titan, "номер потерян после сбоя — идущий титан снова наш, второй не пришёл");
            EventManager.end(server, titan, EventLogic.End.WON);
            h.assertTrue(d.step == Defence.Step.GUNSHIP && d.left == VivaConfig.defenceGunshipDays() * EventText.DAY, "вертолёт — через " + VivaConfig.defenceGunshipDays() + " дня");
            d.left = 0;
            Defence.begin(server, d);
            ActiveEvent gunship = current(server);
            h.assertTrue(gunship != null && gunship.data().getString(BossHuntEvent.TYPE).equals("gunship"), "вертолёт прилетел");
            EventManager.end(server, gunship, EventLogic.End.WON);
            h.assertTrue(d.step == Defence.Step.NUKE, "сбит — отсчёт ракеты");
            Defence.begin(server, d);
            h.assertTrue(d.event == 0, "цели нет — ракета ждёт игроков");
            ActiveEvent rocket = nuke(h);
            h.assertTrue(rocket.remaining() == VivaConfig.defenceNukeDays() * EventText.DAY && !Nexus.saved(server), "отсчёт идёт — мира ещё нет");
            h.assertTrue(!Defence.fighting(server), "неделя отсчёта — ещё не бой: заказы деревни не стоят");
            rocket.data().putInt(NukeEvent.PHASE, NukeEvent.FLIGHT);
            h.assertTrue(Defence.fighting(server), "ракета летит — бой");
            rocket.data().putInt(NukeEvent.PHASE, NukeEvent.COUNTDOWN);
            int week = 7 * EventText.DAY;
            h.assertTrue(!NukeEvent.newDay(week, week - 1) && NukeEvent.newDay(week - EventText.DAY + 1, week - EventText.DAY),
                    "напоминание — через день после объявления, а не сразу за ним");
            rocket.kind().logic.tick(server, rocket);
            h.assertTrue(rocket.remaining() == rocket.total(), "без игроков отсчёт стоит");
            Defence.exploded(server, rocket);
            h.assertTrue(d.step == Defence.Step.OVER && !d.downed && Nexus.saved(server), "пережили — мир на Земле");
            EventManager.end(server, rocket, EventLogic.End.TIME);
            Defence.run(server, 1);
            h.assertTrue(d.step == Defence.Step.OVER, "второй раз не начинается");
        });
    }

    /** Сбитая ракета — тоже конец; остановка оператором шага не отменяет; команда next двигает дальше. */
    @GameTest(template = "empty", batch = BATCH)
    public static void downedStoppedSkipped(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            DefenceData d = DefenceData.get(server);
            Defence.inTests = true;
            try {
                h.assertTrue(!Defence.skip(server), "кода нет — двигать нечего");
                Orion.cancel(server, "test");
                Defence.run(server, 1);
                h.assertTrue(Defence.skip(server) && d.left == 0 && d.step == Defence.Step.MECHS, "ждать не надо");
                ActiveEvent e = mechs(server, 5);
                EventManager.stop(server, null);
                h.assertTrue(d.step == Defence.Step.MECHS && d.event == 0 && d.left == EventText.DAY && !EventManager.isActive(server, EventKind.DEFENCE), "остановлен — шаг вернётся");
                mechs(server, 5);
                h.assertTrue(Defence.skip(server) && d.step == Defence.Step.TITAN && !EventManager.isActive(server, EventKind.DEFENCE), "засчитано, дальше титан");
                d.go(Defence.Step.NUKE, 0);
                ActiveEvent rocket = nuke(h);
                EventManager.end(server, rocket, EventLogic.End.WON);
                h.assertTrue(d.step == Defence.Step.OVER && d.downed, "сбита — конец");
                h.assertTrue(!Nexus.saved(server), "Нексус жив — войне не конец");
            } finally {
                Defence.inTests = false;
            }
        });
    }

    /** Память о шаге переживает сохранение; ивент, пропавший без следа, шаг не вешает. */
    @GameTest(template = "empty", batch = BATCH)
    public static void survivesRestart(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            var access = server.registryAccess();
            DefenceData d = DefenceData.get(server);
            Orion.cancel(server, "test");
            d.go(Defence.Step.GUNSHIP, 12345);
            DefenceData r = DefenceData.load(d.save(new CompoundTag(), access), access);
            h.assertTrue(r.step == Defence.Step.GUNSHIP && r.left == 12345 && r.event == 0 && !r.downed, "отсчёт на месте");
            d.event = 987654;
            d.downed = true;
            r = DefenceData.load(d.save(new CompoundTag(), access), access);
            h.assertTrue(r.event == 987654 && r.downed, "номер ивента на месте");
            Defence.run(server, 1);
            h.assertTrue(d.step == Defence.Step.GUNSHIP && d.event == 0 || current(server) != null, "ивента нет — шаг начнётся сначала");
        });
    }

    /** Жива говорит по порядку и каждое один раз; тексты на месте; записи Летописи открываются всем. */
    @GameTest(template = "empty", batch = BATCH)
    public static void wordsInOrder(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            var lang = Language.getInstance();
            DefenceData d = DefenceData.get(server);
            Orion.cancel(server, "test");
            int stage = dev.rezus.vivacore.stage.ServerStage.get(server);
            dev.rezus.vivacore.stage.ServerStage.set(server, 4);
            Set<String> said = new HashSet<>();
            ServerPlayer p = TestPlayers.player(h);
            d.go(Defence.Step.MECHS, 100);
            Defence.journal(server, p);
            h.assertTrue(Defence.zhivaLine(server, said) == null && Journal.opened(p).isEmpty(), "машин ещё нет");
            mechs(server, 5);
            Defence.journal(server, p);
            line(h, said, "defence.omen");
            h.assertTrue(Journal.opened(p).contains("orion_7") && !Journal.opened(p).contains("infected_4"), "«Последняя сводка»");
            d.go(Defence.Step.TITAN, 100000);
            line(h, said, null);
            d.left = VivaConfig.defenceWarnMinutes() * 1200;
            line(h, said, "defence.titan");
            Defence.journal(server, p);
            h.assertTrue(!Journal.opened(p).contains("hint_sky"), "титан ещё не побеждён");
            d.go(Defence.Step.GUNSHIP, 100000);
            Defence.journal(server, p);
            h.assertTrue(Journal.opened(p).contains("hint_sky"), "«Четыре сотни пуль»");
            line(h, said, "defence.titan.done");
            d.left = 0;
            line(h, said, "defence.gunship");
            d.go(Defence.Step.NUKE, 0);
            line(h, said, "defence.gunship.done");
            ActiveEvent rocket = nuke(h);
            Defence.journal(server, p);
            h.assertTrue(Journal.opened(p).contains("infected_4"), "«Досчитаем»");
            line(h, said, "event.nuke");
            line(h, said, null);
            rocket.setRemaining(EventText.DAY);
            line(h, said, "defence.day");
            rocket.setRemaining(VivaConfig.defenceSoonMinutes() * 1200);
            line(h, said, "defence.hour");
            Defence.exploded(server, rocket);
            line(h, said, "defence.survived");
            line(h, said, "defence.nexus");
            line(h, said, null);
            said.add("defence.downed");
            for (String k : said) h.assertTrue(lang.has("vivacore.zhiva." + k) && lang.has("vivacore.zhiva." + k + ".after") && Defence.occasion(k) != null, "слова и лицо: " + k);
            for (Defence.Step s : Defence.Step.values()) {
                h.assertTrue(lang.has("vivacore.event.command.defence.step." + s.name().toLowerCase(java.util.Locale.ROOT)), "шаг в команде: " + s);
            }
            dev.rezus.vivacore.stage.ServerStage.set(server, stage);
        });
    }

    /** Больной босс: заражённые машины и мобы Spore ему свои, здоровые и игроки — враги; болезнь переживает сохранение. Файлы вида на месте. */
    @GameTest(template = "empty", batch = BATCH)
    public static void sickBossTakesSide(GameTestHelper h) {
        OrionMachine boss = h.spawn(ArmyEntities.type(MachineType.GUNSHIP), new BlockPos(2, 3, 2));
        OrionMachine sick = h.spawn(ArmyEntities.type(MachineType.INFANTRY_LIGHT_INFECTED), new BlockPos(1, 1, 1));
        OrionMachine well = h.spawn(ArmyEntities.type(MachineType.INFANTRY_LIGHT), new BlockPos(3, 1, 3));
        boss.setNoAi(true);
        h.assertTrue(Factions.isTarget(boss, sick) && !Factions.isTarget(boss, well), "здоровый — за ОРИОН");
        boss.setSick(true);
        h.assertTrue(!Factions.isTarget(boss, sick) && !Factions.isTarget(sick, boss) && Factions.isTarget(boss, well), "больной — за заражение");
        CompoundTag tag = new CompoundTag();
        boss.addAdditionalSaveData(tag);
        OrionMachine copy = ArmyEntities.type(MachineType.GUNSHIP).create(h.getLevel());
        copy.readAdditionalSaveData(tag);
        h.assertTrue(copy.sick() && copy.infected(), "после загрузки тоже болен");
        List.of(boss, sick, well).forEach(net.minecraft.world.entity.Entity::discard);
        for (String id : List.of("mech_titan", "gunship")) {
            for (String f : List.of("geo/entity/%s_infected.geo.json", "textures/entity/%s_infected.png", "textures/entity/%s_infected_glowmask.png")) {
                String path = "/assets/vivacore/" + f.formatted(id);
                h.assertTrue(VivaCore.class.getResource(path) != null, "нет файла " + path);
            }
        }
        h.succeed();
    }

    private static void line(GameTestHelper h, Set<String> said, String want) {
        String got = Defence.zhivaLine(h.getLevel().getServer(), said);
        h.assertTrue(java.util.Objects.equals(got, want), "Жива: " + got + ", ждали " + want);
        if (got != null) said.add(got);
    }

    /** Машины из настроек по умолчанию — заражённые и существуют; боссы шагов есть. */
    @GameTest(template = "empty", batch = BATCH)
    public static void configIsReal(GameTestHelper h) {
        for (String s : VivaConfig.defenceMachines()) {
            MachineType t = MachineType.byId(s);
            h.assertTrue(t != null && t.infected, "заражённая машина: " + s);
        }
        h.assertTrue(BossType.byId("mech_titan") != null && BossType.byId("gunship") != null, "титан и вертолёт в events.boss.types");
        h.succeed();
    }
}
