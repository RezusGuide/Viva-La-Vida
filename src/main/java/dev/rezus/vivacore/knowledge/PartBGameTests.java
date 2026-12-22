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
            h.assertTrue(VivaConfig.STORY_TABLE.get().equals(VivaConfig.STORY_TABLE.getDefault()) && VivaConfig.STORY_TABLE.get().contains("4|51|outbreak|outbreak,weather:snow"),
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
}
