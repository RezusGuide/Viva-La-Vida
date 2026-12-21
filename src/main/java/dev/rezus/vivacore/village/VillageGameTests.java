package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.journal.Journal;
import dev.rezus.vivacore.journal.JournalData;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeManager;
import dev.rezus.vivacore.knowledge.TestKnowledge;
import dev.rezus.vivacore.knowledge.item.MemoryCrystalItem;
import dev.rezus.vivacore.orders.OrdersRegistry;
import dev.rezus.vivacore.protection.SiteProtection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Деревня, староста и магия (задача 24). Своего номера в «09 Тесты» нет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VillageGameTests {
    private VillageGameTests() {}

    /** Деревня на время теста своя; потом как было. Всё — в одном тике. */
    private static void with(GameTestHelper h, Runnable body) {
        var server = h.getLevel().getServer();
        VillageData d = VillageData.get(server);
        CompoundTag before = d.save(new CompoundTag(), server.registryAccess());
        d.point = null;
        d.box = null;
        d.elder = null;
        d.elderHome = null;
        try {
            body.run();
        } finally {
            Elder.remove(h.getLevel());
            VillageData old = VillageData.load(before, server.registryAccess());
            d.point = old.point;
            d.yaw = old.yaw;
            d.box = old.box;
            d.elder = old.elder;
            d.elderHome = old.elderHome;
            d.introduced.clear();
            d.introduced.addAll(old.introduced);
            d.again.clear();
            d.again.addAll(old.again);
            d.arrived.clear();
            d.arrived.addAll(old.arrived);
            d.met.clear();
            d.met.addAll(old.met);
        }
    }

    private static String key(Component c) {
        return c != null && c.getContents() instanceof TranslatableContents t ? t.getKey() : String.valueOf(c);
    }

    /** Без своей кровати — в деревню, со своей — домой; общий спавн мира не трогаем; точка в стене — выше. */
    @GameTest(template = "empty")
    public static void respawnsInVillage(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        BlockPos spawn = h.getLevel().getSharedSpawnPos();
        var usual = new DimensionTransition(h.getLevel(), spawn.getCenter(), Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING);
        with(h, () -> {
            for (int i = 0; i < 4; i++) h.getLevel().setBlockAndUpdate(at.above(i), Blocks.AIR.defaultBlockState());
            h.assertTrue(Village.respawn(p, usual) == null, "деревни нет — как обычно");
            Village.setPoint(p.server, at, 90);
            var to = Village.respawn(p, usual);
            h.assertTrue(to != null && to.pos().distanceTo(Vec3.atBottomCenterOf(at)) < 0.01 && to.yRot() == 90, "возрождение в деревне: " + to);
            h.getLevel().setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            to = Village.respawn(p, usual);
            h.assertTrue(to != null && to.pos().y >= at.getY() + 1, "точка занята камнем — выше");
            h.getLevel().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            p.setRespawnPosition(Level.OVERWORLD, spawn, 0, false, false);
            h.assertTrue(Village.respawn(p, usual) == null, "своя кровать важнее");
            h.assertTrue(Village.respawn(p, DimensionTransition.missingRespawnBlock(h.getLevel(), p, DimensionTransition.DO_NOTHING)) != null,
                    "кровать сломана — снова в деревню");
            h.assertTrue(h.getLevel().getSharedSpawnPos().equals(spawn), "спавн мира на месте");
        });
        h.succeed();
    }

    /** Коробка деревни защищена от мобов и взрывов; игрок в ней ломает (21.12: за блоки деревни — репутация). Магия в коробке блоки не меняет. */
    @GameTest(template = "empty")
    public static void villageIsProtected(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        p.setGameMode(GameType.SURVIVAL);
        BlockPos in = h.absolutePos(new BlockPos(1, 1, 1)), out = in.above(2);
        with(h, () -> {
            h.getLevel().setBlockAndUpdate(in, Blocks.STONE.defaultBlockState());
            h.assertFalse(SiteProtection.isProtected(h.getLevel(), in), "коробки нет — не защищено");
            VillageData.get(p.server).box = BoundingBox.fromCorners(in, in.above());
            h.assertTrue(SiteProtection.isProtected(h.getLevel(), in) && !SiteProtection.isProtected(h.getLevel(), out), "ровно коробка");
            var e = new BlockEvent.BreakEvent(h.getLevel(), in, h.getLevel().getBlockState(in), p);
            NeoForge.EVENT_BUS.post(e);
            h.assertFalse(e.isCanceled(), "игрок в деревне ломать может");
            h.assertFalse(SiteProtection.blocksPlayer(h.getLevel(), in), "для игрока деревня не постройка");
            Magic.casting(true);
            try {
                h.assertFalse(h.getLevel().setBlockAndUpdate(in, Blocks.ICE.defaultBlockState()), "заклинание блок в деревне не меняет");
                h.assertTrue(h.getLevel().setBlockAndUpdate(out, Blocks.ICE.defaultBlockState()), "а снаружи — меняет");
            } finally {
                Magic.casting(false);
            }
            h.getLevel().setBlockAndUpdate(out, Blocks.AIR.defaultBlockState());
            h.assertTrue(h.getLevel().setBlockAndUpdate(in, Blocks.AIR.defaultBlockState()), "сам мир — может");
        });
        h.succeed();
    }

    /** Дорога: далеко — ждём кота (без мода кота остаётся метка), дошёл — запомнили; точка есть в Летописи; данные переживают запись. */
    @GameTest(template = "empty")
    public static void wayToVillage(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        with(h, () -> {
            VillageData d = VillageData.get(p.server);
            BlockPos far = p.blockPosition().east(500);
            Village.setPoint(p.server, far, 0);
            h.assertTrue(Village.walk(p, false), "далеко — ещё в пути");
            h.assertFalse(d.arrived.contains(p.getUUID()), "не дошёл");
            h.assertTrue(far.equals(dev.rezus.vivacore.knowledge.Tablet.state(p, "").village().orElse(null)), "метка в Летописи");
            Village.setPoint(p.server, p.blockPosition().east(5), 0);
            h.assertFalse(Village.walk(p, false), "рядом — дошёл, больше не проверяем");
            h.assertTrue(d.arrived.contains(p.getUUID()), "запомнили");
            d.box = new BoundingBox(1, 2, 3, 4, 5, 6);
            HolderLookup.Provider reg = p.server.registryAccess();
            VillageData copy = VillageData.load(d.save(new CompoundTag(), reg), reg);
            h.assertTrue(copy.point.equals(d.point) && copy.box.maxZ() == 6 && copy.arrived.equals(d.arrived), "запись и чтение");
        });
        h.succeed();
    }

    /**
     * Пробуждение (21.12, Батыр): кот сначала выговаривается — без кота разговор ждёт его и никуда не ведёт; без разговора
     * (introSeconds 0) сразу ведёт. Ведёт к старосте, а не к точке деревни; место старосты переживает запись. Номера нет.
     */
    @GameTest(template = "empty")
    public static void catTalksThenLeadsToElder(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        int every = VivaConfig.villageIntroSeconds();
        with(h, () -> {
            VillageData d = VillageData.get(p.server);
            BlockPos far = p.blockPosition().east(500);
            Village.setPoint(p.server, far, 0);
            h.assertTrue(Village.target(p.server).equals(far), "старосты нет — к точке");
            Cat elder = Elder.place(h.getLevel(), Vec3.atBottomCenterOf(far.north(40)), 0);
            h.assertTrue(Village.target(p.server).equals(far.north(40)) && elder.blockPosition().equals(d.elderHome), "староста есть — к нему");
            d.introduced.remove(p.getUUID());
            for (int i = 0; i < 30; i++) Village.walk(p, false);
            h.assertFalse(d.introduced.contains(p.getUUID()), "кота нет — разговор ждёт его");
            VivaConfig.VILLAGE_INTRO_SECONDS.set(0);
            Village.walk(p, false);
            h.assertTrue(d.introduced.contains(p.getUUID()), "без разговора — сразу дальше");
            HolderLookup.Provider reg = p.server.registryAccess();
            VillageData copy = VillageData.load(d.save(new CompoundTag(), reg), reg);
            h.assertTrue(d.elderHome.equals(copy.elderHome) && copy.introduced.contains(p.getUUID()), "запись и чтение");
            h.assertTrue(net.minecraft.locale.Language.getInstance().has("vivacore.companion.intro." + Village.INTRO_LINES), "строки есть");
        });
        VivaConfig.VILLAGE_INTRO_SECONDS.set(every);
        h.succeed();
    }

    /**
     * /viva admin intro reset (21.12): до выхода ничего не начинается; при входе — у спавна мира, флаги пробуждения, дороги и
     * знакомства сняты, даже если игрок успел дойти после команды. Вещи и репутация те же. Второй вход — обычный.
     */
    @GameTest(template = "empty")
    public static void introResetStartsOver(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        with(h, () -> {
            VillageData d = VillageData.get(p.server);
            Village.setPoint(p.server, p.blockPosition(), 0); // стоит в самой деревне, как Батыр
            java.util.UUID id = p.getUUID();
            d.introduced.add(id);
            d.arrived.add(id);
            d.met.add(id);
            p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.BREAD, 3));
            int reputation = Reputation.get(p);
            h.assertFalse(Village.wakeAgain(p), "без команды вход обычный");
            Vec3 before = p.position();
            Village.resetIntro(p);
            h.assertTrue(p.position().equals(before) && !d.introduced.contains(id) && d.again.contains(id), "ждёт следующего входа");
            HolderLookup.Provider reg = p.server.registryAccess();
            h.assertTrue(VillageData.load(d.save(new CompoundTag(), reg), reg).again.contains(id), "переживает перезапуск сервера");
            d.arrived.add(id); // успел дойти до выхода
            d.met.add(id);
            h.assertTrue(Village.wakeAgain(p), "вход после сброса");
            h.assertFalse(d.introduced.contains(id) || d.arrived.contains(id) || d.met.contains(id) || d.again.contains(id), "флаги сняты");
            BlockPos spawn = p.server.overworld().getSharedSpawnPos();
            h.assertTrue(p.level() == p.server.overworld() && Math.hypot(p.getX() - spawn.getX(), p.getZ() - spawn.getZ()) < 24, "проснулся у спавна мира: " + p.position());
            h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.BREAD) == 3 && Reputation.get(p) == reputation, "вещи и репутация те же");
            h.assertFalse(Village.wakeAgain(p), "второй вход — обычный");
        });
        h.succeed();
    }

    /** Староста: житель, неуязвим, один; рыба и бирка его не берут; знакомство — один раз; сказание попадает в журнал. */
    @GameTest(template = "empty")
    public static void elderTalks(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.NAME_TAG));
        with(h, () -> {
            Cat first = Elder.place(h.getLevel(), p.position(), 0);
            h.assertTrue(first instanceof dev.rezus.vivacore.village.npc.Resident && first.isPersistenceRequired() && first.hasCustomName(), "житель с именем");
            h.assertFalse(first.hurt(h.getLevel().damageSources().playerAttack(p), 100), "удар не действует");
            Cat second = Elder.place(h.getLevel(), p.position(), 0);
            h.assertTrue(first.isRemoved() && !second.isRemoved(), "староста один");
            Cat stale = EntityType.CAT.create(h.getLevel());
            stale.addTag(Elder.TAG);
            stale.setPos(p.position());
            h.assertFalse(h.getLevel().addFreshEntity(stale), "прежний староста из старого чанка не появится");
            var e = new PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, second);
            NeoForge.EVENT_BUS.post(e);
            h.assertTrue(e.isCanceled() && !second.isTame() && p.getMainHandItem().getCount() == 1, "бирку не взял, приручить нельзя (рыба — угощение, ReputationGameTests)");
            h.assertTrue(VillageData.get(p.server).met.contains(p.getUUID()), "познакомились");
            h.assertTrue(key(Elder.hello(p)).startsWith("vivacore.elder.hello.") || key(Elder.hello(p)).equals("vivacore.elder.magic.hint"),
                    "второй раз — обычное приветствие: " + key(Elder.hello(p)));
            p.setData(VivaRegistries.JOURNAL, JournalData.EMPTY);
            TestKnowledge.with(p.server, 1, List.of(), () -> {
                h.assertTrue(key(Elder.answer(p, "tale")).equals("vivacore.journal.entry.tale_1.text"), "первое сказание");
                h.assertTrue(Journal.opened(p).contains("tale_1"), "и оно в журнале");
                h.assertTrue(key(Elder.answer(p, "tale")).equals("vivacore.journal.entry.tale_2.text"), "второе");
                h.assertTrue(key(Elder.answer(p, "tale")).equals("vivacore.elder.tale.later"), "остальные — на следующих стадиях");
                h.assertTrue(Elder.answer(p, "magic") == null && !Elder.options(p).contains("magic"), "мода с магией нет — вопроса нет");
            });
        });
        h.succeed();
    }

    /** Магия: без знания нельзя; староста учит со стадии 2 и после N заказов; страницы и кристаллы это знание не несут. */
    @GameTest(template = "empty")
    public static void elderTeachesMagic(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        p.setGameMode(GameType.SURVIVAL);
        int need = VivaConfig.villageMagicOrders();
        Knowledge magic = TestKnowledge.elder(Magic.KNOWLEDGE, 2, "minecraft:book");
        TestKnowledge.with(p.server, 1, List.of(magic), () -> {
            h.assertFalse(Magic.allowed(p), "без знания колдовать нельзя");
            orders(p, need);
            h.assertTrue(Magic.answer(p) == Magic.Answer.EARLY, "стадия 1 — рано");
            h.assertTrue(TestKnowledge.page(p.server, p.getUUID()) == null, "на страницу не попадает");
        });
        TestKnowledge.with(p.server, 2, List.of(magic), () -> {
            orders(p, need - 1);
            h.assertTrue(Magic.answer(p) == Magic.Answer.ORDERS && Magic.left(p) == 1, "не хватает одного заказа");
            h.assertTrue(key(Elder.answer(p, "magic")).equals("vivacore.elder.magic.orders") && !Magic.allowed(p), "пока нет");
            h.assertTrue(TestKnowledge.page(p.server, p.getUUID()) == null, "на страницу не попадает и на своей стадии");
            orders(p, need);
            h.assertTrue(Elder.options(p).contains("magic"), "вопрос о знаках есть");
            h.assertTrue(key(Elder.answer(p, "magic")).equals("vivacore.elder.magic.given"), "научил");
            h.assertTrue(Magic.allowed(p) && KnowledgeManager.knows(p.getUUID(), magic), "теперь можно");
            h.assertTrue(Magic.answer(p) == Magic.Answer.KNOWN, "второй раз не учит");
            ItemStack crystal = new ItemStack(VivaRegistries.MEMORY_CRYSTAL.get());
            h.assertTrue(MemoryCrystalItem.write(p, crystal, magic) == MemoryCrystalItem.Write.ELDER_ONLY && !crystal.has(VivaRegistries.MEMORY),
                    "в кристалл не записать");
        });
        h.succeed();
    }

    private static void orders(ServerPlayer p, int total) {
        p.setData(OrdersRegistry.PROGRESS, p.getData(OrdersRegistry.PROGRESS).withTotal(total));
    }

    /** Полная сборка: в Drawn Magic есть всё, во что вмешиваются миксины; книга закрыта знанием старосты. */
    @GameTest(template = "empty")
    public static void drawnMagicIsLocked(GameTestHelper h) {
        if (!net.neoforged.fml.ModList.get().isLoaded("glyphcast")) {
            h.succeed();
            return;
        }
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        p.setGameMode(GameType.SURVIVAL);
        Knowledge k = KnowledgeManager.index(p.server).get(Magic.KNOWLEDGE);
        h.assertTrue(k != null && k.elderOnly() && k.items().contains(BuiltInRegistries.ITEM.get(Magic.TOME)), "знание закрывает книгу: " + k);
        try {
            var cast = Class.forName("com.glyphcast.spell.SpellCaster").getMethod("handleCast", ServerPlayer.class, int.class, Vec3.class, Vec3.class);
            float hurt = 4;
            p.setHealth(hurt);
            int heal = ((Enum<?>) Class.forName("com.glyphcast.spell.Spell").getField("HEAL").get(null)).ordinal();
            cast.invoke(null, p, heal, p.getLookAngle(), Vec3.ZERO);
            h.assertTrue(p.getHealth() == hurt && !Magic.active(), "без знания исцеление не сработало: " + p.getHealth());
            TestKnowledge.with(p.server, 2, List.of(), () -> { // знания нет в списке — закрывать нечего
                try {
                    cast.invoke(null, p, heal, p.getLookAngle(), Vec3.ZERO);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
            h.assertTrue(p.getHealth() > hurt && !Magic.active(), "без замка — сработало: " + p.getHealth());
            p.getInventory().clearContent();
            Class.forName("com.glyphcast.item.TomeGift").getMethod("onLogin", ServerPlayer.class).invoke(null, p);
            h.assertTrue(p.getInventory().isEmpty(), "книгу при входе мод больше не дарит");
        } catch (ReflectiveOperationException e) {
            h.fail("Drawn Magic изменился: " + e);
        }
        h.succeed();
    }
}
