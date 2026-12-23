package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Страницы знаний с боссов и из сундуков (задача 23, п. 2; номеров в «09 Тесты» нет). */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class KnowledgePagesGameTests {
    private KnowledgePagesGameTests() {}

    private static final String BATCH = "knowledge_pages";

    private static List<ItemEntity> pages(ServerLevel level, BlockPos at) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(6), i -> i.getItem().is(VivaRegistries.KNOWLEDGE_PAGE.get()));
    }

    /** Страница — неизученное текущей стадии; всё изучено — прошлой; совсем всё — ничего. */
    @GameTest(template = "empty", batch = BATCH)
    public static void pagePicksUnlearned(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Knowledge a = TestKnowledge.of("a", 1, "minecraft:bread"), b = TestKnowledge.of("b", 2, "minecraft:bow"),
                c = TestKnowledge.of("c", 2, "minecraft:apple"), d = TestKnowledge.of("d", 3, "minecraft:stick");
        TestKnowledge.with(server, 2, List.of(a, b, c, d), () -> {
            ServerPlayer p = TestPlayers.player(h);
            RandomSource r = RandomSource.create(5);
            Learning.learn(p, b);
            for (int i = 0; i < 20; i++) h.assertTrue(KnowledgePages.pick(server, p.getUUID(), r, Set.of()) == c, "одно неизученное стадии 2");
            Learning.learn(p, c);
            h.assertTrue(KnowledgePages.pick(server, p.getUUID(), r, Set.of()) == a, "стадия 2 изучена — прошлая, а не закрытая 3");
            Learning.learn(p, a);
            h.assertTrue(KnowledgePages.pick(server, p.getUUID(), r, Set.of()) == null, "изучено всё — страницы нет");
        });
        h.succeed();
    }

    /** Таблицы по умолчанию разбираются; сундук построек с шансом 1 даёт страницу, чужая таблица — нет. */
    @GameTest(template = "empty", batch = BATCH)
    public static void chestsGivePages(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (String line : VivaConfig.PAGE_MOBS.getDefault()) h.assertTrue(KnowledgePages.Mob.parse(line) != null, "строка не разобрана: " + line);
        h.assertTrue(KnowledgePages.chestChance(ResourceLocation.parse("iceandfire:chest/fire_dragon_male_cave")) > 0, "логово дракона");
        h.assertTrue(KnowledgePages.chestChance(ResourceLocation.parse("aether:chests/dungeon/bronze/bronze_dungeon")) > 0, "подземелье Aether");
        h.assertTrue(KnowledgePages.chestChance(ResourceLocation.parse("minecraft:chests/simple_dungeon")) == 0, "чужой таблицы нет");
        List<? extends String> was = VivaConfig.pageChests();
        ServerPlayer p = TestPlayers.player(h);
        try {
            VivaConfig.PAGE_CHESTS.set(List.of("vivacore:chests/supply_crate|1"));
            h.assertTrue(count(level, p, "vivacore:chests/supply_crate") == 1, "ящик: одна страница");
            h.assertTrue(count(level, p, "minecraft:chests/simple_dungeon") == 0, "подземелье: нет");
            h.assertTrue(count(level, null, "vivacore:chests/supply_crate") == 1, "без игрока (воронка) — тоже страница");
        } finally {
            VivaConfig.PAGE_CHESTS.set(was);
        }
        h.succeed();
    }

    private static long count(ServerLevel level, ServerPlayer p, String table) {
        LootParams.Builder b = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.ZERO);
        if (p != null) b.withParameter(LootContextParams.THIS_ENTITY, p);
        return level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(table)))
                .getRandomItems(b.create(LootContextParamSets.CHEST)).stream().filter(s -> s.is(VivaRegistries.KNOWLEDGE_PAGE.get()) && s.has(VivaRegistries.KNOWLEDGE_ID)).count();
    }

    /** В JEI у игрока в выживании нет имён, выдающих будущее: яиц машин и стен лаборатории — никогда, деталей ОРИОНа — до своей стадии. */
    @GameTest(template = "empty")
    public static void viewerSecrets(GameTestHelper h) {
        var egg = dev.rezus.vivacore.army.ArmyEntities.egg(dev.rezus.vivacore.army.MachineType.TANK).get();
        var wall = dev.rezus.vivacore.orion.block.OrionBlocks.ORION_WALL_ITEM.get();
        var chip = dev.rezus.vivacore.orion.OrionItems.COMBAT_CHIP.get();
        h.assertTrue(ViewerSecrets.secret(egg, 5, 3) && ViewerSecrets.secret(wall, 5, 3), "яйца машин и стены лаборатории не видны и на стадии 5");
        for (var item : List.of(chip, dev.rezus.vivacore.orion.OrionItems.BRASS_KEY.get(), VivaRegistries.IMPLANT_DEVICE_ITEM.get())) {
            h.assertTrue(ViewerSecrets.secret(item, 2, 3) && !ViewerSecrets.secret(item, 3, 3), "до стадии 3 не видно, с неё видно: " + item);
        }
        h.assertFalse(ViewerSecrets.secret(net.minecraft.world.item.Items.IRON_INGOT, 1, 3) || ViewerSecrets.secret(VivaRegistries.TABLET.get(), 1, 3), "обычные предметы на месте");
        h.succeed();
    }

    /** Верный код отключил стража ядра рядом с игроком: победы не было — страницы и слов «бой окончен» нет. */
    @GameTest(template = "empty", batch = "knowledge_pages_shutdown", timeoutTicks = 100)
    public static void shutDownMachineGivesNoPage(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h);
        var guardian = dev.rezus.vivacore.army.ArmyEntities.type(dev.rezus.vivacore.army.MachineType.CORE_GUARDIAN).create(h.getLevel());
        guardian.setPos(p.getX() + 4, p.getY() + 1, p.getZ());
        h.getLevel().addFreshEntity(guardian);
        var by = h.getLevel().damageSources().playerAttack(p);
        guardian.hurt(by, 1);
        h.assertTrue(KnowledgePages.killer(guardian, by) == p, "пока машина работает, победитель — игрок");
        guardian.shutDown();
        h.assertTrue(guardian.isDeadOrDying(), "машина отключилась");
        h.assertTrue(KnowledgePages.killer(guardian, by) == null, "у отключённой машины победителя нет");
        h.assertTrue(pages(h.getLevel(), p.blockPosition()).isEmpty(), "страниц нет");
        guardian.discard();
        h.succeed();
    }

    /**
     * Каждый моб таблицы, который есть в сборке: убит игроком (настоящим уроном, а не функцией) — страницы у ног игрока.
     * В dev из таблицы есть ванильные и машины ОРИОНа, в полной сборке — драконы, Bosses'Rise и Aether.
     */
    @GameTest(template = "empty", batch = "knowledge_pages_mobs", timeoutTicks = 400)
    public static void bossesGivePages(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        int stage = ServerStage.get(level.getServer());
        ServerStage.set(level.getServer(), 5);
        List<? extends String> was = VivaConfig.pageMobs();
        List<String> sure = new ArrayList<>();
        for (String line : was) {
            KnowledgePages.Mob m = KnowledgePages.Mob.parse(line);
            sure.add(m.type() + "|1|" + m.pages() + "|0");
        }
        List<String> bad = new ArrayList<>();
        int checked = 0;
        ServerPlayer p = TestPlayers.player(h);
        VivaConfig.PAGE_MOBS.set(sure);
        try {
            for (String line : sure) {
                KnowledgePages.Mob m = KnowledgePages.Mob.parse(line);
                var type = BuiltInRegistries.ENTITY_TYPE.getOptional(m.type()).orElse(null);
                if (type == null) continue;
                Entity e = type.create(level);
                if (!(e instanceof LivingEntity boss)) {
                    bad.add(m.type() + " — не существо");
                    continue;
                }
                boss.setPos(p.getX() + 4, p.getY() + 1, p.getZ());
                checked++;
                // смертельный удар: часть боссов режет урон — добиваем тем же источником
                var by = level.damageSources().playerAttack(p);
                boss.setHealth(1);
                boss.hurt(by, 1000);
                if (!boss.isDeadOrDying()) {
                    boss.setHealth(0);
                    boss.die(by);
                }
                int got = pages(level, p.blockPosition()).stream().mapToInt(i -> i.getItem().getCount()).sum();
                if (got != m.pages()) bad.add(m.type() + " — страниц " + got + " вместо " + m.pages());
                pages(level, p.blockPosition()).forEach(Entity::discard);
                boss.discard();
            }
        } finally {
            VivaConfig.PAGE_MOBS.set(was);
            ServerStage.set(level.getServer(), stage);
        }
        VivaCore.LOGGER.info("Viva Core GameTest: страницы с боссов проверены — {} видов", checked);
        h.assertTrue(checked >= 4 && bad.isEmpty(), "боссы: " + bad);
        h.succeed();
    }
}
