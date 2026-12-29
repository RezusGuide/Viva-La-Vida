package dev.rezus.vivacore.knowledge;

import com.google.gson.JsonParser;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.compat.CyberCapacity;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.stage.Stages;

import dev.rezus.vivacore.zhiva.ZhivaCloseness;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Часть Б знаний (docs/knowledge/part-b.md): виды, цепочки, подвиги. Номеров в «09 Тесты» нет. Как и в
 * {@link KnowledgeGameTests}, каждый тест подставляет свои знания и проходит в одном тике.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PartBGameTests {
    private static final String EMPTY = "empty";
    private static final String BATCH = "knowledge_b";

    private PartBGameTests() {}

    /** @param more остальные поля файла, с запятой впереди */
    private static Knowledge k(String id, int stage, String more) {
        return KnowledgeLoader.parse("tb_" + id + Long.toHexString(System.nanoTime()), JsonParser.parseString(
                "{\"name\":\"" + id + "\",\"stage\":\"" + Stages.name(stage) + "\"" + more + "}"));
    }

    private static void with(GameTestHelper h, int stage, List<Knowledge> list, Runnable body) {
        TestKnowledge.with(h.getLevel().getServer(), stage, list, body);
        h.succeed();
    }

    private static boolean knows(ServerPlayer p, Knowledge k) {
        return KnowledgeManager.knows(p.getUUID(), k);
    }

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 1, 1));
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return p;
    }

    /** Встреча ничего не запирает и не считается ни в испытании, ни в порогах; моб в Jade — «???» до изучения. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void encounterLocksNothing(GameTestHelper h) {
        Knowledge skill = k("bread", 1, ",\"items\":[\"minecraft:bread\"]");
        Knowledge meet = k("skeleton", 1, ",\"kind\":\"encounter\",\"items\":[\"minecraft:bone\",\"minecraft:bone_block\"],\"entities\":[\"minecraft:skeleton\"]");
        with(h, 1, List.of(skill, meet), () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h);
            KnowledgeIndex index = KnowledgeManager.index(server);
            h.assertTrue(!KnowledgeAccess.allowed(p, new ItemStack(Items.BREAD)), "умение запирает хлеб");
            h.assertTrue(KnowledgeAccess.allowed(p, new ItemStack(Items.BONE)) && KnowledgeAccess.allowed(p, Blocks.BONE_BLOCK), "добыча встречи открыта сразу");
            h.assertTrue(!KnowledgeAccess.allowed(p, EntityType.SKELETON), "скелет до встречи — «???»");
            h.assertTrue(index.of(Items.BONE).isEmpty() && index.about(Items.BONE).equals(List.of(meet)), "кость не заперта, но о ней есть знание");
            h.assertTrue(StageTrial.missing(server, 1).equals(List.of(skill)), "в испытании — только умение: " + StageTrial.missing(server, 1));

            int bond = ZhivaCloseness.bond(p).points();
            h.assertTrue(Learning.learn(p, meet) == Learning.Result.LEARNED, "встреча изучается");
            h.assertTrue(KnowledgeAccess.allowed(p, EntityType.SKELETON), "после встречи скелет назван");
            h.assertTrue(StageTrial.percent(server, 1) == 0 && !StageTrial.percentReached(server, 1, 1), "встреча не двигает проценты");
            h.assertTrue(ZhivaCloseness.bond(p).points() == bond + VivaConfig.bondPointsPerEncounter(), "близость за встречу");
            h.assertTrue(CyberCapacity.tenths(p) == VivaConfig.cyberEncounterTenths(), "вместимость за встречу");
            Learning.learn(p, skill);
            h.assertTrue(StageTrial.percent(server, 1) == 100 && StageTrial.isReady(server, 1), "умение двигает");
            h.assertTrue(ZhivaCloseness.bond(p).points() == bond + VivaConfig.bondPointsPerEncounter() + VivaConfig.bondPointsPerKnowledge(), "близость за умение");
            h.assertTrue(KnowledgePages.pick(server, player(h).getUUID(), p.getRandom(), java.util.Set.of()) == skill, "на странице — умение, не встреча");
        });
    }

    /** Знания мода: у каждой стадии есть умения, а сдвинутые доли испытания — от них (docs/knowledge/part-b.md, раздел 2). */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void kindsInData(GameTestHelper h) {
        KnowledgeManager.resetForTests();
        KnowledgeIndex index = KnowledgeManager.index(h.getLevel().getServer());
        h.assertTrue(index.get("ghast").kind() == Knowledge.Kind.ENCOUNTER && index.get("furnace").skill(), "виды прочитаны");
        h.assertTrue(index.skillsOf(1).size() == 22, "умений стадии 1: " + index.skillsOf(1).size());
        h.assertTrue(StageTrial.required(22, 80) == 17 && StageTrial.required(52, 65) == 33 && StageTrial.required(48, 65) == 31
                && StageTrial.required(77, 60) == 46 && StageTrial.required(20, 60) == 12, "сколько нужно на испытание");
        boolean thrown = false;
        try {
            k("kind", 1, ",\"kind\":\"encunter\"");
        } catch (com.google.gson.JsonParseException e) {
            thrown = e.getMessage().contains("encunter");
        }
        h.assertTrue(thrown, "опечатка в виде не замечена");
        h.succeed();
    }

    /** Старый конфиг: доли испытания и пороги событий переходят на счёт по умениям; своё — остаётся. */
    @GameTest(template = EMPTY, batch = "design_migration")
    public static void oldConfigMovesToPartB(GameTestHelper h) {
        var trial = VivaConfig.KNOWLEDGE_TRIAL_PERCENT.get();
        var table = VivaConfig.STORY_TABLE.get();
        try {
            VivaConfig.partBMigrationForTests(false);
            VivaConfig.KNOWLEDGE_TRIAL_PERCENT.set(List.of(80, 50, 60, 60, 60));
            VivaConfig.STORY_TABLE.set(List.of("1|50|fullmoon|fullmoon", "2|37|zombie|zombie,bloodmoon", "2|48|boss:yeti|boss",
                    "3|50|meteor|meteor,weather:rain", "3|60|marauders|marauders", "4|40|noticed|noticed", "4|49|outbreak|outbreak,weather:snow",
                    "4|57|army|", "5|0|nuke|nuke*0.2"));
            h.assertTrue(VivaConfig.migrateForTests(), "перенос сработал");
            h.assertTrue(VivaConfig.KNOWLEDGE_TRIAL_PERCENT.get().equals(List.of(80, 65, 65, 60, 60)), "доли: " + VivaConfig.KNOWLEDGE_TRIAL_PERCENT.get());
            h.assertTrue(VivaConfig.STORY_TABLE.get().equals(VivaConfig.STORY_TABLE.getDefault()) && VivaConfig.STORY_TABLE.get().contains("4|44|outbreak|outbreak,weather:snow"),
                    "пороги: " + VivaConfig.STORY_TABLE.get());
            VivaConfig.partBMigrationForTests(false);
            VivaConfig.KNOWLEDGE_TRIAL_PERCENT.set(List.of(80, 40, 60, 60, 60));
            VivaConfig.STORY_TABLE.set(List.of("2|37|zombie|zombie"));
            VivaConfig.migrateForTests();
            h.assertTrue(VivaConfig.KNOWLEDGE_TRIAL_PERCENT.get().equals(List.of(80, 40, 60, 60, 60)) && VivaConfig.STORY_TABLE.get().equals(List.of("2|37|zombie|zombie")),
                    "свои числа Батыра остались");
        } finally {
            VivaConfig.partBMigrationForTests(true);
            VivaConfig.KNOWLEDGE_TRIAL_PERCENT.set(trial);
            VivaConfig.STORY_TABLE.set(table);
        }
        h.succeed();
    }

    /** Конфиг, где часть Б уже побывала: пороги стадии 4 снижаются один раз; своя таблица и вернувшаяся прежняя остаются. */
    @GameTest(template = EMPTY, batch = "design_migration")
    public static void storyMovesForChains(GameTestHelper h) {
        var table = VivaConfig.STORY_TABLE.get();
        List<String> before = List.of("1|50|fullmoon|fullmoon", "2|50|zombie|zombie,bloodmoon", "2|63|boss:yeti|boss", "3|58|meteor|meteor,weather:rain",
                "3|64|marauders|marauders", "4|41|noticed|noticed", "4|51|outbreak|outbreak,weather:snow", "4|57|army|", "5|0|nuke|nuke*0.2");
        try {
            VivaConfig.partBMigrationForTests(true);
            VivaConfig.storyChainsMigrationForTests(false);
            VivaConfig.STORY_TABLE.set(before);
            h.assertTrue(VivaConfig.migrateForTests(), "перенос сработал");
            h.assertTrue(VivaConfig.STORY_TABLE.get().equals(VivaConfig.STORY_TABLE.getDefault()), "пороги: " + VivaConfig.STORY_TABLE.get());
            VivaConfig.STORY_TABLE.set(before);
            VivaConfig.migrateForTests();
            h.assertTrue(VivaConfig.STORY_TABLE.get().equals(before), "второй раз не трогает");
            VivaConfig.storyChainsMigrationForTests(false);
            VivaConfig.STORY_TABLE.set(List.of("4|41|noticed|noticed"));
            VivaConfig.migrateForTests();
            h.assertTrue(VivaConfig.STORY_TABLE.get().equals(List.of("4|41|noticed|noticed")), "своя таблица осталась");
        } finally {
            VivaConfig.storyChainsMigrationForTests(true);
            VivaConfig.STORY_TABLE.set(table);
        }
        h.succeed();
    }

    /** Ядерный удар уходит из таблицы один раз, в том числе из своей; остальные строки и пулы остаются. */
    @GameTest(template = EMPTY, batch = "design_migration")
    public static void nukeLeavesStory(GameTestHelper h) {
        var table = VivaConfig.STORY_TABLE.get();
        h.assertTrue(VivaConfig.STORY_TABLE.getDefault().stream().noneMatch(x -> x.contains("nuke")), "в новой таблице удара нет");
        try {
            VivaConfig.nukeMigrationForTests(false);
            VivaConfig.STORY_TABLE.set(List.of("1|50|fullmoon|fullmoon", "4|44|outbreak|outbreak,nuke*0.1,weather:snow", "5|0|nuke|nuke*0.2", "5|50|nuke|raid*2, meteor"));
            h.assertTrue(VivaConfig.migrateForTests(), "перенос сработал");
            h.assertTrue(VivaConfig.STORY_TABLE.get().equals(List.of("1|50|fullmoon|fullmoon", "4|44|outbreak|outbreak,weather:snow", "5|50|raid|raid*2, meteor")),
                    "таблица: " + VivaConfig.STORY_TABLE.get());
            VivaConfig.STORY_TABLE.set(List.of("5|10|nuke|"));
            VivaConfig.migrateForTests();
            h.assertTrue(VivaConfig.STORY_TABLE.get().equals(List.of("5|10|nuke|")), "второй раз не трогает: оператор может вернуть");
        } finally {
            VivaConfig.nukeMigrationForTests(true);
            VivaConfig.STORY_TABLE.set(table);
        }
        h.succeed();
    }

    private static final String BREAD = ",\"items\":[\"minecraft:bread\"]", BOW = ",\"items\":[\"minecraft:bow\"]",
            APPLE = ",\"items\":[\"minecraft:apple\"]", STICK = ",\"items\":[\"minecraft:stick\"]";

    private static String requires(Knowledge... list) {
        return ",\"requires\":[" + java.util.Arrays.stream(list).map(x -> '"' + x.id() + '"').collect(java.util.stream.Collectors.joining(",")) + "]";
    }

    private static KnowledgeQueue queue(ServerPlayer p) {
        return p.getData(VivaRegistries.KNOWLEDGE_QUEUE);
    }

    /** Цепочка: найденное раньше не пропадает и не приходит раньше срока; потом — по одному, не чаще chainDelaySeconds. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void chainWaitsAndComesOneByOne(GameTestHelper h) {
        Knowledge first = k("first", 1, BREAD), second = k("second", 1, BOW + requires(first)),
                third = k("third", 1, APPLE + requires(first)), last = k("last", 1, STICK + requires(second));
        with(h, 1, List.of(first, second, third, last), () -> {
            ServerPlayer p = player(h);
            long now = h.getLevel().getServer().getTickCount(), delay = VivaConfig.KNOWLEDGE_CHAIN_DELAY.getDefault() * 20L;
            h.assertTrue(delay == 600 && VivaConfig.knowledgeChainDelaySeconds() == 30, "задержка 30 с");
            Learning.onItemSeen(p, Items.STICK);
            Learning.onItemSeen(p, Items.BOW);
            Learning.onItemSeen(p, Items.APPLE);
            h.assertTrue(!knows(p, second) && !knows(p, third) && !knows(p, last), "без первого — ничего");
            h.assertTrue(queue(p).ids().equals(List.of(last.id(), second.id(), third.id())), "всё запомнено по порядку: " + queue(p).ids());
            h.assertTrue(Learning.learn(p, second) == Learning.Result.WAITING, "второй раз в очередь не встаёт");
            h.assertTrue(Learning.release(p, now + 100000) == null, "сколько ни жди — первого нет");

            Learning.onItemSeen(p, Items.BREAD);
            h.assertTrue(knows(p, first) && !knows(p, second), "первое — сразу, второе — после задержки");
            h.assertTrue(Learning.release(p, now + delay - 1) == null, "рано");
            h.assertTrue(Learning.release(p, now + delay) == second && knows(p, second) && !knows(p, third), "через 30 с — одно");
            h.assertTrue(Learning.release(p, now + delay + 20) == null, "следующее — ещё через 30 с");
            h.assertTrue(Learning.release(p, now + 2 * delay) == last, "«последнее» раньше стояло в очереди, и его «сначала» уже изучено");
            h.assertTrue(Learning.release(p, now + 3 * delay) == third && queue(p).isEmpty(), "очередь разобрана");
            Learning.forget(p.getUUID());
        });
    }

    /** Страница и кристалл цепочку не обходят; изученное раньше цепочек не отнимается; выданное командой из очереди уходит. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void chainPagesAndOldKnowledge(GameTestHelper h) {
        Knowledge first = k("first", 1, BREAD), second = k("second", 1, BOW + requires(first)), later = k("later", 2, APPLE + requires(first));
        with(h, 1, List.of(first, second, later), () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, dev.rezus.vivacore.knowledge.item.KnowledgePageItem.of(second.id()).copyWithCount(2));
            Runnable read = () -> p.gameMode.useItem(p, p.serverLevel(), p.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
            read.run();
            h.assertTrue(!knows(p, second) && queue(p).has(second.id()) && p.getMainHandItem().getCount() == 1, "страница прочитана, знание ждёт");
            read.run();
            h.assertTrue(p.getMainHandItem().getCount() == 1, "вторая такая же страница зря не тратится");
            h.assertTrue(Learning.learn(p, later) == Learning.Result.STAGE_CLOSED && !queue(p).has(later.id()), "закрытая стадия — как раньше");

            ServerPlayer old = player(h);
            KnowledgeCommands.change(old.getUUID(), List.of(second), true);
            Learning.recheck(old);
            Learning.release(old, server.getTickCount() + 100000);
            h.assertTrue(knows(old, second) && Learning.learn(old, second) == Learning.Result.ALREADY, "изученное раньше остаётся");
            h.assertTrue(!KnowledgeAccess.allowed(p, new ItemStack(Items.BOW)) && KnowledgeAccess.allowed(old, new ItemStack(Items.BOW)), "и лук у него открыт");

            KnowledgeCommands.change(p.getUUID(), List.of(second), true);
            Learning.release(p, server.getTickCount() + 100000);
            h.assertTrue(queue(p).isEmpty(), "выданное командой в очереди не стоит");
            var tag = KnowledgeQueue.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, filled("a", "b")).getOrThrow();
            h.assertTrue(KnowledgeQueue.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow().ids().equals(List.of("a", "b")), "очередь сохраняется по порядку");
        });
    }

    private static KnowledgeQueue filled(String... ids) {
        KnowledgeQueue q = new KnowledgeQueue();
        for (String id : ids) q.add(id);
        return q;
    }

    /** Битые цепочки не запирают навсегда; в данных мода их нет; в чат — одна строка на несколько знаний. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void chainsAreSafe(GameTestHelper h) {
        Knowledge a = k("a", 1, BREAD), late = k("late", 2, BOW), x = k("x", 1, APPLE), y = k("y", 1, STICK + requires(x));
        List<Knowledge> fixed = KnowledgeLoader.checkChains(List.of(a, late, x.withRequires(List.of(y.id(), a.id())), y,
                k("lost", 1, BREAD + ",\"requires\":[\"no_such\",\"" + a.id() + "\",\"" + late.id() + "\"]")), java.util.Set.of());
        h.assertTrue(fixed.get(4).requires().equals(List.of(a.id())), "нет такого и будущая стадия — убраны: " + fixed.get(4).requires());
        h.assertTrue(fixed.get(2).requires().equals(List.of(a.id())) && fixed.get(3).requires().equals(List.of(x.id())), "круг разорван в одном месте");

        KnowledgeManager.resetForTests();
        KnowledgeIndex index = KnowledgeManager.index(h.getLevel().getServer());
        long chains = index.all().stream().filter(k -> !k.requires().isEmpty()).count();
        h.assertTrue(chains > 20 && index.get("stone_tools").requires().contains("wooden_tools"), "цепочек в моде: " + chains);

        var one = (net.minecraft.network.chat.contents.TranslatableContents) Learning.chatLine(List.of(a, late, x)).getContents();
        var many = (net.minecraft.network.chat.contents.TranslatableContents) Learning.chatLine(List.of(a, late, x, y)).getContents();
        h.assertTrue(one.getKey().equals("vivacore.knowledge.learned") && many.getKey().equals("vivacore.knowledge.learned_more")
                && many.getArgs()[1].equals(2), "три — все, четыре — два и ещё два");
        h.succeed();
    }

    // --- подвиги ---

    private static Knowledge feat(String id, int stage, String feat) {
        return k(id, stage, ",\"kind\":\"feat\",\"icon\":\"minecraft:clock\",\"feat\":{" + feat.replace('\'', '"') + "}");
    }

    /** Подвиги-числа: статистика, заказы, журнал — задним числом; закрытая стадия ждёт; ничего не запирают и в испытание не идут. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void featsFromStats(GameTestHelper h) {
        Knowledge boat = feat("boat", 1, "'type':'stat','stat':'minecraft:boat_one_cm','goal':300000,'scale':100,'mode':'sum'");
        Knowledge orders = feat("orders", 1, "'type':'orders','goal':10"), early = feat("early", 2, "'type':'orders','goal':5");
        Knowledge tales = feat("tales", 1, "'type':'journal','ids':['tale_1','tale_2'],'goal':2,'mode':'set'");
        Knowledge skill = k("bread", 1, BREAD);
        with(h, 1, List.of(boat, orders, early, tales, skill), () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h);
            p.getStats().setValue(p, net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.BOAT_ONE_CM), 124050);
            p.setData(dev.rezus.vivacore.orders.OrdersRegistry.PROGRESS, p.getData(dev.rezus.vivacore.orders.OrdersRegistry.PROGRESS).withTotal(9));
            Feats.check(p, true);
            h.assertTrue(!knows(p, boat) && boat.feat().shown(Feats.value(p, boat)) == 1240 && boat.feat().shownGoal() == 3000, "счётчик 1240 из 3000");
            h.assertTrue(!knows(p, orders) && !knows(p, early) && Feats.done(p, early), "стадия закрыта — ждёт, но сделано");

            int bond = ZhivaCloseness.bond(p).points();
            p.getStats().setValue(p, net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.BOAT_ONE_CM), 300000);
            Feats.check(p, false);
            h.assertTrue(knows(p, boat) && ZhivaCloseness.bond(p).points() == bond + VivaConfig.bondPointsPerFeat(), "3000 блоков — подвиг и близость");
            h.assertTrue(CyberCapacity.tenths(p) == VivaConfig.cyberFeatTenths(), "вместимость за подвиг");
            h.assertTrue(StageTrial.missing(server, 1).equals(List.of(skill)) && StageTrial.percent(server, 1) == 0, "в испытание не идёт");
            p.setData(dev.rezus.vivacore.orders.OrdersRegistry.PROGRESS, p.getData(dev.rezus.vivacore.orders.OrdersRegistry.PROGRESS).withTotal(10));
            ServerStage.set(server, 2);
            Feats.check(p, false);
            h.assertTrue(knows(p, orders) && knows(p, early), "десять заказов; подвиг стадии 2 пришёл с ней");

            for (String id : List.of("tale_1", "tale_2")) {
                h.assertTrue(!knows(p, tales), "сказания не все");
                p.setData(VivaRegistries.JOURNAL, p.getData(VivaRegistries.JOURNAL).with(id));
                Feats.check(p, false);
            }
            h.assertTrue(knows(p, tales), "оба сказания");
            h.assertTrue(dev.rezus.vivacore.knowledge.item.MemoryCrystalItem.write(p, new ItemStack(VivaRegistries.MEMORY_CRYSTAL.get()), boat)
                    == dev.rezus.vivacore.knowledge.item.MemoryCrystalItem.Write.FEAT, "подвиг в кристалл не записать");
        });
    }

    private static net.minecraft.world.entity.LivingEntity mob(GameTestHelper h, EntityType<? extends net.minecraft.world.entity.Mob> type) {
        var m = h.spawnWithNoFreeWill(type, new BlockPos(1, 1, 1));
        m.setPersistenceRequired();
        return m;
    }

    /** Подвиги-победы: засчитано всем, кто ранил, а не последнему; набор из разных; ручной не в счёт; общий счёт — участникам. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void featsFromKills(GameTestHelper h) {
        Knowledge one = feat("one", 1, "'type':'kill','entities':['minecraft:ocelot'],'goal':1,'mode':'once','credit':'damagers'");
        Knowledge set = feat("set", 1, "'type':'kill','entities':['minecraft:ocelot','minecraft:polar_bear'],'goal':2,'mode':'set','credit':'damagers'");
        Knowledge wild = feat("wild", 1, "'type':'kill','entities':['minecraft:wolf'],'goal':1,'mode':'once','credit':'damagers','wild':true");
        Knowledge all = feat("shared", 1, "'type':'kill','entities':['minecraft:parrot'],'goal':2,'credit':'damagers','shared':true");
        Knowledge during = feat("during", 1, "'type':'kill','namespaces':['minecraft'],'during':'outbreak','goal':1,'credit':'damagers'");
        with(h, 1, List.of(one, set, wild, all, during), () -> {
            ServerPlayer a = player(h), b = player(h), idle = player(h);
            for (ServerPlayer x : List.of(a, b, idle)) Feats.OFF_LIST.put(x.getUUID(), x);
            var level = h.getLevel();
            var cow = mob(h, EntityType.OCELOT);
            cow.hurt(level.damageSources().playerAttack(a), 1);
            cow.invulnerableTime = 0;
            cow.hurt(level.damageSources().playerAttack(b), 1000);
            h.assertTrue(cow.isDeadOrDying(), "корова жива: " + cow.getHealth());
            h.assertTrue(knows(a, one) && knows(b, one) && !knows(idle, one), "победа — обоим, кто ранил, и больше никому: " + knows(a, one) + " " + knows(b, one)
                    + " " + knows(idle, one) + ", счёт " + Feats.value(a, one) + " " + Feats.value(b, one) + ", ранили " + cow.getPersistentData());
            h.assertTrue(!knows(a, set) && Feats.value(a, set) == 1, "один из двух");
            mob(h, EntityType.OCELOT).hurt(level.damageSources().playerAttack(a), 1000);
            h.assertTrue(Feats.value(a, set) == 1, "вторая корова — не новая");
            mob(h, EntityType.POLAR_BEAR).hurt(level.damageSources().playerAttack(a), 1000);
            h.assertTrue(knows(a, set) && !knows(b, set), "оба вида — подвиг");

            var tame = (net.minecraft.world.entity.animal.Wolf) mob(h, EntityType.WOLF);
            tame.tame(b);
            tame.hurt(level.damageSources().playerAttack(a), 1000);
            h.assertTrue(!knows(a, wild), "ручной волк не в счёт");
            mob(h, EntityType.WOLF).hurt(level.damageSources().playerAttack(a), 1000);
            h.assertTrue(knows(a, wild), "дикий — в счёт");
            h.assertTrue(!knows(a, during) && Feats.value(a, during) == 0, "вспышки нет — не считается");

            mob(h, EntityType.PARROT).hurt(level.damageSources().playerAttack(a), 1000);
            h.assertTrue(!knows(a, all) && Feats.value(idle, all) == 1, "общий счёт виден всем");
            mob(h, EntityType.PARROT).hurt(level.damageSources().playerAttack(b), 1000);
            Feats.check(a, false);
            Feats.check(idle, false);
            h.assertTrue(knows(a, all) && knows(b, all) && !knows(idle, all), "общий подвиг — тем, кто участвовал");
            Feats.OFF_LIST.clear();
        });
    }

    /** Измерение, биом, верховой зверь и победа в ивенте; рядом — только у «near». */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void featsFromPlaces(GameTestHelper h) {
        var level = h.getLevel();
        String biome = level.getBiome(h.absolutePos(new BlockPos(1, 1, 1))).unwrapKey().orElseThrow().location().toString();
        Knowledge dim = feat("dim", 1, "'type':'dimension','ids':['" + level.dimension().location() + "'],'goal':1,'mode':'once'");
        Knowledge far = feat("far", 1, "'type':'dimension','ids':['" + level.dimension().location() + "','minecraft:the_end'],'goal':2,'mode':'set'");
        Knowledge bio = feat("bio", 1, "'type':'biome','ids':['" + biome + "'],'goal':1,'mode':'set'");
        Knowledge ride = feat("ride", 1, "'type':'ride','entities':['minecraft:horse'],'owned':true,'goal':1,'mode':'once'");
        Knowledge near = feat("near", 1, "'type':'event','event':'marauders','result':'won','goal':1,'mode':'once','credit':'near'");
        Knowledge online = feat("online", 1, "'type':'event','event':'marauders','result':'won','goal':1,'mode':'once','credit':'online'");
        with(h, 1, List.of(dim, far, bio, ride, near, online), () -> {
            ServerPlayer p = player(h);
            Feats.check(p, false);
            h.assertTrue(knows(p, dim) && !knows(p, far) && Feats.value(p, far) == 1 && !knows(p, bio), "измерение — сразу, биом — на редкой сверке");
            Feats.check(p, true);
            h.assertTrue(knows(p, bio), "биом");
            var horse = h.spawnWithNoFreeWill(EntityType.HORSE, new BlockPos(1, 1, 1));
            p.startRiding(horse, true);
            Feats.check(p, false);
            h.assertTrue(!knows(p, ride), "чужая лошадь");
            horse.setOwnerUUID(p.getUUID());
            Feats.check(p, false);
            h.assertTrue(knows(p, ride), "своя лошадь");
            p.stopRiding();
            horse.discard();

            var away = net.minecraft.core.GlobalPos.of(level.dimension(), p.blockPosition().offset(500, 0, 0));
            Feats.eventWon(p, dev.rezus.vivacore.events.EventKind.ZOMBIE, null);
            h.assertTrue(!knows(p, online), "другой ивент");
            Feats.eventWon(p, dev.rezus.vivacore.events.EventKind.MARAUDERS, away);
            h.assertTrue(knows(p, online) && !knows(p, near), "далеко от налёта");
            Feats.eventWon(p, dev.rezus.vivacore.events.EventKind.MARAUDERS, net.minecraft.core.GlobalPos.of(level.dimension(), p.blockPosition().offset(60, 0, 0)));
            h.assertTrue(knows(p, near), "отбились рядом");
        });
    }

    /** 32 подвига мода: читаются, у каждого своя цель; без мода — просто нет; ошибки названы. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void featsInData(GameTestHelper h) {
        KnowledgeManager.resetForTests();
        KnowledgeIndex index = KnowledgeManager.index(h.getLevel().getServer());
        var files = h.getLevel().getServer().getResourceManager().listResources("knowledge", id -> id.getNamespace().equals("vivacore") && id.getPath().contains("/feat_"));
        h.assertTrue(files.size() == 32, "файлов подвигов: " + files.size());
        boolean full = net.neoforged.fml.ModList.get().isLoaded("spore") && net.neoforged.fml.ModList.get().isLoaded("northstar");
        h.assertTrue(full ? index.feats().size() == 32 : index.feats().size() >= 10, "подвигов загружено: " + index.feats().size());
        for (Knowledge k : index.feats()) {
            h.assertTrue(k.kind() == Knowledge.Kind.FEAT && k.items().isEmpty() && k.icon() != Items.AIR && k.icon() != null, k.id() + ": иконка");
            h.assertTrue(k.feat().mode() != Feat.Mode.SET || k.feat().ids().size() == k.feat().goal(), k.id() + ": набор и цель");
            h.assertTrue(k.feat().type() != Feat.Type.EVENT && k.feat().event().isEmpty() || dev.rezus.vivacore.events.EventKind.byId(k.feat().event()) != null, k.id() + ": ивент");
        }
        for (String bad : List.of("'type':'kil','goal':1", "'type':'stat','goal':1", "'type':'stat','stat':'minecraft:no_such','goal':1", "'type':'orders','goal':0")) {
            boolean thrown = false;
            try {
                feat("bad", 1, bad);
            } catch (com.google.gson.JsonParseException e) {
                thrown = true;
            }
            h.assertTrue(thrown, "ошибка не замечена: " + bad);
        }
        FeatProgress done = new FeatProgress();
        done.add("a", 2.5);
        done.add("a", 1);
        done.best("b", 7);
        done.best("b", 3);
        done.mark("c", "x");
        var tag = FeatProgress.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, done).getOrThrow();
        FeatProgress back = FeatProgress.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow();
        h.assertTrue(back.number("a") == 3.5 && back.number("b") == 7 && back.set("c").equals(java.util.Set.of("x")), "сохраняется");
        java.util.UUID who = java.util.UUID.randomUUID();
        FeatData data = new FeatData();
        data.add("z", java.util.Set.of(who));
        FeatData loaded = FeatData.load(data.save(new net.minecraft.nbt.CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.assertTrue(loaded.count("z") == 1 && loaded.took("z", who) && !loaded.took("z", java.util.UUID.randomUUID()), "общий счёт сохраняется");
        h.succeed();
    }

    /** Летопись: счёт подвига заранее (только открытых стадий), очередь; пакет доходит целым. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void tabletShowsPartB(GameTestHelper h) {
        Knowledge boat = feat("boat", 1, "'type':'stat','stat':'minecraft:boat_one_cm','goal':300000,'scale':100,'mode':'sum'");
        Knowledge later = feat("later", 2, "'type':'orders','goal':5");
        Knowledge first = k("bread", 1, BREAD);
        with(h, 1, List.of(boat, later, first), () -> {
            ServerPlayer p = player(h);
            p.getStats().setValue(p, net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.BOAT_ONE_CM), 124050);
            KnowledgeQueue q = new KnowledgeQueue();
            q.add(first.id());
            p.setData(VivaRegistries.KNOWLEDGE_QUEUE, q);
            var state = Tablet.state(p, "");
            h.assertTrue(state.progress().contains(new dev.rezus.vivacore.knowledge.net.TabletNetwork.Progress(boat.id(), 1240, 3000))
                    && state.progress().stream().noneMatch(x -> x.id().equals(later.id())), "счёт: " + state.progress());
            h.assertTrue(state.waiting().equals(List.of(first.id())) && state.missing().equals(List.of(first.id())), "очередь и испытание");
            var buf = io.netty.buffer.Unpooled.buffer();
            dev.rezus.vivacore.knowledge.net.TabletNetwork.State.CODEC.encode(buf, state);
            h.assertTrue(dev.rezus.vivacore.knowledge.net.TabletNetwork.State.CODEC.decode(buf).equals(state) && !buf.isReadable(), "пакет");
        });
    }

    /** Корабль: путь — только в воздухе и того же корабля; посадка — высота полёта и скорость касания. Под днищем и под водой. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void shipFeatsMath(GameTestHelper h) {
        java.util.UUID a = java.util.UUID.randomUUID(), b = java.util.UUID.randomUUID();
        MachineFeats.Flight f = new MachineFeats.Flight();
        h.assertTrue(f.next(a, new net.minecraft.world.phys.Vec3(0, 64, 0), false, 0).equals(MachineFeats.Move.NONE), "стоит на земле");
        f.next(a, new net.minecraft.world.phys.Vec3(0, 90, 0), true, 20);
        var move = f.next(a, new net.minecraft.world.phys.Vec3(30, 90, 40), true, 40);
        h.assertTrue(move.path() == 50 && move.speed() == 50 && move.landed() == 0, "50 блоков за секунду: " + move);
        f.next(a, new net.minecraft.world.phys.Vec3(30, 310, 40), true, 240);
        f.next(a, new net.minecraft.world.phys.Vec3(30, 70, 40), true, 440);
        f.next(a, new net.minecraft.world.phys.Vec3(30, 66, 40), true, 460);
        move = f.next(a, new net.minecraft.world.phys.Vec3(30, 64, 40), false, 480);
        h.assertTrue(move.landed() == 310 && move.touch() == 4, "сел с 310 на 4 блоках в секунду: " + move);
        h.assertTrue(f.next(a, new net.minecraft.world.phys.Vec3(30, 64, 40), false, 500).landed() == 0, "посадка одна");
        f.next(a, new net.minecraft.world.phys.Vec3(30, 310, 40), true, 520);
        h.assertTrue(f.next(b, new net.minecraft.world.phys.Vec3(900, 64, 40), false, 540).equals(MachineFeats.Move.NONE), "другой корабль — всё сначала");

        var level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(1, 1, 1));
        for (int y = 0; y < 8; y++) level.setBlockAndUpdate(o.above(y), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        var box = new net.minecraft.world.phys.AABB(o.above(3)).inflate(0.01, 0, 0.01);
        h.assertTrue(MachineFeats.airborne(level, box), "под днищем пусто");
        level.setBlockAndUpdate(o.above(1), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        h.assertTrue(!MachineFeats.airborne(level, box), "земля в двух блоках");
        var in = o.getBottomCenter();
        var hull = new net.minecraft.world.phys.AABB(o);
        h.assertTrue(MachineFeats.depth(level, in, hull) == 0, "воды нет");
        for (int y = 1; y < 6; y++) level.setBlock(o.above(y), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
        double deep = MachineFeats.depth(level, in, hull);
        for (int y = 1; y < 6; y++) level.setBlockAndUpdate(o.above(y), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        h.assertTrue(deep == 6, "глубина от воды над корпусом: " + deep);
        h.succeed();
    }

    /** Поезд идёт по расписанию — путь хозяину; стоит, без расписания, сошёл или чужой — нет. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void trainFeat(GameTestHelper h) {
        Knowledge way = feat("train", 1, "'type':'train_distance','goal':25,'mode':'sum','credit':'owner'");
        with(h, 1, List.of(way), () -> {
            ServerPlayer p = player(h), other = player(h);
            var trains = com.simibubi.create.Create.RAILWAYS.trains;
            var train = new com.simibubi.create.content.trains.entity.Train(java.util.UUID.randomUUID(), p.getUUID(), null, new java.util.ArrayList<>(), new java.util.ArrayList<>(), false, 0);
            trains.put(train.id, train);
            try {
                train.speed = 0.5;
                Feats.check(p, false);
                h.assertTrue(Feats.value(p, way) == 0, "без расписания");
                train.runtime.setSchedule(new com.simibubi.create.content.trains.schedule.Schedule(), false);
                train.runtime.completed = false;
                train.runtime.paused = false;
                train.runtime.state = com.simibubi.create.content.trains.schedule.ScheduleRuntime.State.IN_TRANSIT;
                train.speed = 0;
                Feats.check(p, false);
                h.assertTrue(Feats.value(p, way) == 0, "стоит");
                train.speed = -0.5;
                Feats.check(p, false);
                Feats.check(other, false);
                h.assertTrue(Feats.value(p, way) == 10 && Feats.value(other, way) == 0, "полблока в тик — 10 блоков за секунду, хозяину");
                train.derailed = true;
                Feats.check(p, false);
                train.derailed = false;
                h.assertTrue(Feats.value(p, way) == 10 && !knows(p, way), "сошёл с рельсов");
                Feats.check(p, false);
                Feats.check(p, false);
                h.assertTrue(knows(p, way), "25 блоков");
            } finally {
                trains.remove(train.id);
            }
        });
    }

    /** Нагрузка сети Create: настоящий мотор и пресс; стоящая сеть — ноль. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 100)
    public static void stressFeat(GameTestHelper h) {
        BlockPos motor = new BlockPos(0, 2, 1), press = new BlockPos(1, 2, 1);
        h.setBlock(press, com.simibubi.create.AllBlocks.CRUSHING_WHEEL.getDefaultState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, net.minecraft.core.Direction.Axis.X));
        h.setBlock(motor, com.simibubi.create.AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, net.minecraft.core.Direction.EAST));
        h.runAfterDelay(20, () -> {
            var be = (com.simibubi.create.content.kinetics.base.KineticBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(press));
            h.assertTrue(be != null && be.getSpeed() != 0, "сеть крутится");
            double su = MachineFeats.stress(be), want = Math.abs(be.getSpeed()) * be.calculateStressApplied();
            h.assertTrue(want > 0 && su == want, "нагрузка " + su + ", ждали " + want);
            ServerPlayer p = player(h);
            BlockPos at = h.absolutePos(press);
            p.setPos(at.getX() + 0.5, at.getY() + 1.5, at.getZ() + 0.5);
            p.setXRot(90);
            h.assertTrue(MachineFeats.stress(p) == su, "под взглядом игрока: " + MachineFeats.stress(p));
            p.setXRot(-90);
            h.assertTrue(MachineFeats.stress(p) == 0, "смотрит в небо");
            h.setBlock(motor, net.minecraft.world.level.block.Blocks.AIR);
            h.setBlock(press, net.minecraft.world.level.block.Blocks.AIR);
            h.succeed();
        });
    }

    /** Пушка: дальность от места выстрела, стрелок — ближайший к ней; не враг не в счёт. Снаряд изображает стрела. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void cannonFeat(GameTestHelper h) {
        Knowledge far = feat("cannon", 1, "'type':'cannon_range','goal':200,'mode':'best','enemies_only':true");
        with(h, 1, List.of(far), () -> {
            var level = h.getLevel();
            ServerPlayer p = player(h);
            Feats.OFF_LIST.put(p.getUUID(), p);
            level.players().add(p);
            var shell = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, level);
            var cow = EntityType.COW.create(level);
            var zombie = EntityType.ZOMBIE.create(level);
            try {
                shell.setPos(p.position().add(5, 0, 0));
                MachineFeats.shot(level, shell);
                shell.setPos(p.position().add(150, 0, 0));
                shell.setDeltaMovement(10, 0, 0);
                zombie.setPos(p.position().add(155, 0, 0));
                MachineFeats.hit(level, zombie);
                h.assertTrue(Feats.value(p, far) == 150 && !knows(p, far), "150 блоков: " + Feats.value(p, far));
                zombie.setPos(p.position().add(400, 0, 0));
                MachineFeats.hit(level, zombie);
                h.assertTrue(Feats.value(p, far) == 150, "снаряд не рядом с целью");
                shell.setPos(p.position().add(206, 0, 0));
                cow.setPos(p.position().add(206, 0, 0));
                MachineFeats.hit(level, cow);
                h.assertTrue(!knows(p, far), "корова не враг");
                zombie.setPos(p.position().add(206, 0, 0));
                MachineFeats.hit(level, zombie);
                h.assertTrue(knows(p, far), "201 блок");
            } finally {
                level.players().remove(p);
                Feats.OFF_LIST.clear();
                shell.discard();
            }
        });
    }

    /**
     * Только в полной сборке (без Sable и Big Cannons проходит сразу): 32 подвига на месте, возраст дракона и импланты
     * читаются, корабль Sable под сущностью виден и меряется, настоящий снаряд большой пушки засчитан стрелку.
     */
    @GameTest(template = "wheels", batch = "knowledge_b_full", timeoutTicks = 260)
    public static void featsFullPack(GameTestHelper h) {
        var mods = net.neoforged.fml.ModList.get();
        if (!mods.isLoaded("sable") || !mods.isLoaded("createbigcannons") || !mods.isLoaded("iceandfire")) {
            h.succeed();
            return;
        }
        var level = h.getLevel();
        KnowledgeIndex index = KnowledgeManager.index(level.getServer());
        h.assertTrue(index.feats().size() == 32, "подвигов загружено: " + index.feats().size());
        var dragon = (net.minecraft.world.entity.LivingEntity) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                .get(net.minecraft.resources.ResourceLocation.parse("iceandfire:fire_dragon")).create(level);
        int stage = dev.rezus.vivacore.compat.DragonCompat.stage(dragon);
        h.assertTrue(stage >= 1 && stage <= 5, "возраст дракона: " + stage);
        ServerPlayer p = player(h);
        h.assertTrue(dev.rezus.vivacore.compat.ChromewareCompat.implantCount(p) == 0 && !dev.rezus.vivacore.compat.ChromewareCompat.isBroken(), "импланты читаются");

        for (int x = 0; x < 12; x++) for (int z = 0; z < 14; z++) h.setBlock(new BlockPos(x, 0, z), net.minecraft.world.level.block.Blocks.OBSIDIAN);
        // площадка полной сборки стоит в настоящем мире: убрать рельеф, чтобы было куда падать
        for (int x = 0; x < 12; x++) for (int z = 0; z < 14; z++) for (int y = 1; y < 18; y++) h.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR);
        var at = net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(6, 12, 7)));
        var src = level.getServer().createCommandSourceStack().withPosition(at).withLevel(level).withPermission(4);
        level.getServer().getCommands().performPrefixedCommand(src, "sable spawn platform 3 minecraft:oak_planks");
        var rider = h.spawn(EntityType.PILLAGER, new BlockPos(6, 14, 7));
        rider.setPersistenceRequired();
        dev.rezus.vivacore.compat.SableCompat.Ship[] seen = new dev.rezus.vivacore.compat.SableCompat.Ship[1];
        boolean[] flew = new boolean[1];
        h.onEachTick(() -> {
            var ship = dev.rezus.vivacore.compat.SableCompat.ship(rider);
            if (ship == null) return;
            flew[0] |= MachineFeats.airborne(level, ship.box());
            seen[0] = ship;
        });
        // пушка: снаряд с места игрока летит в зомби за 9 блоков
        level.players().add(p);
        Feats.OFF_LIST.put(p.getUUID(), p);
        p.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 1, 1))));
        var zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(10, 1, 1));
        zombie.setPersistenceRequired();
        var shell = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("createbigcannons:shot")).create(level);
        shell.setPos(p.position().add(1, 1, 0));
        shell.setDeltaMovement(2, 0, 0);
        level.addFreshEntity(shell);
        // бой: только что созданный моб в полной сборке урона не получает, поэтому бьём через секунду
        ServerPlayer mate = player(h);
        Feats.OFF_LIST.put(mate.getUUID(), mate);
        var machine = dev.rezus.vivacore.army.ArmyEntities.type(dev.rezus.vivacore.army.MachineType.SWARM_UNIT)
                .spawn(level, h.absolutePos(new BlockPos(3, 2, 11)), net.minecraft.world.entity.MobSpawnType.SPAWN_EGG);
        machine.setNoAi(true);
        boolean[] dead = new boolean[1];
        double before = Feats.value(p, index.get("feat_machines")); // счёт общий и хранится в мире: смотрим прирост
        h.runAfterDelay(20, () -> {
            machine.hurt(level.damageSources().playerAttack(mate), 1);
            machine.invulnerableTime = 0;
            machine.hurt(level.damageSources().playerAttack(p), 10000);
            dead[0] = machine.isDeadOrDying();
        });
        h.runAfterDelay(120, () -> {
            level.players().remove(p);
            Feats.OFF_LIST.clear();
            Knowledge cannon = index.get("feat_cannon");
            double hit = Feats.value(p, cannon);
            dev.rezus.vivacore.VivaCore.LOGGER.info("Viva Core, подвиги в полной сборке: дракон {}, корабль {}, был в воздухе {}, на земле {}, пушка {}", stage, seen[0], flew[0],
                    seen[0] != null && !MachineFeats.airborne(level, seen[0].box()), hit);
            Knowledge machines = index.get("feat_machines");
            h.assertTrue(dead[0] && Feats.value(p, machines) == before + 1 && FeatData.get(level.getServer()).took(machines.id(), p.getUUID())
                    && FeatData.get(level.getServer()).took(machines.id(), mate.getUUID()), "убитая машина засчитана обоим: " + dead[0] + " "
                    + before + " → " + Feats.value(p, machines));
            h.assertTrue(shell.getType() != EntityType.PIG, "снаряд Big Cannons не найден");
            h.assertTrue(hit > 6 && hit < 12, "дальность попадания: " + hit);
            h.assertTrue(seen[0] != null && seen[0].pos().distanceTo(at) < 40, "корабль под сущностью: " + seen[0]);
            h.assertTrue(flew[0] && !MachineFeats.airborne(level, seen[0].box()), "летел и сел");
            level.getServer().getCommands().performPrefixedCommand(src, "sable remove @l");
            h.succeed();
        });
    }
}
