package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.stage.ServerStage;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Задача 22, п. 3: правила добычи кота по стадии сервера (сам кот в dev не запущен — его сторону проверяет
 * VlvGameTests.lootByStage в форке). Номера в «09 Тесты» нет.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BoryaLootGameTests {
    private BoryaLootGameTests() {}

    @GameTest(template = "empty", batch = "borya_loot")
    public static void catLootByStage(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        int stage = ServerStage.get(server);
        int before = stage;
        try {
            ServerStage.set(server, 1);
            h.assertTrue(BoryaLoot.minedAs(h.getLevel(), Blocks.DIAMOND_ORE.defaultBlockState()).is(Blocks.STONE), "алмазная руда до 2-й стадии — камень");
            h.assertTrue(BoryaLoot.minedAs(h.getLevel(), Blocks.DEEPSLATE_IRON_ORE.defaultBlockState()).is(Blocks.DEEPSLATE), "глубинная — глубинный сланец");
            h.assertTrue(BoryaLoot.minedAs(h.getLevel(), Blocks.COAL_ORE.defaultBlockState()).is(Blocks.COAL_ORE), "уголь открыт");
            ItemStack cobble = new ItemStack(Items.COBBLESTONE, 5);
            h.assertTrue(BoryaLoot.lootItem(h.getLevel(), cobble) == cobble, "открытое — тот же стак");
            Item brass = BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:brass_ingot"));
            h.assertTrue(BoryaLoot.stageOf(server, brass) > 1, "латунь закрыта на 1-й стадии: " + BoryaLoot.stageOf(server, brass));
            ItemStack r = BoryaLoot.lootItem(h.getLevel(), new ItemStack(brass, 3));
            h.assertTrue(!r.is(brass) && r.getCount() == 3 && BoryaLoot.stageOf(server, r.getItem()) <= 1, "латунь заменена доступным: " + r);
            for (int roll = 0; roll < 8; roll++) {
                Item rep = BoryaLoot.replacement(server, 1, roll);
                h.assertTrue(BoryaLoot.stageOf(server, rep) <= 1, "замена сама доступна: " + rep);
            }
            ServerStage.set(server, 2);
            h.assertTrue(BoryaLoot.minedAs(h.getLevel(), Blocks.DIAMOND_ORE.defaultBlockState()).is(Blocks.DIAMOND_ORE), "на 2-й стадии алмазы — алмазы");
        } finally {
            ServerStage.set(server, before);
        }
        h.succeed();
    }
}
