package dev.rezus.vivacore.schematic;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Чертежи в наградах (задача 23, п. 5; номеров в «09 Тесты» нет). */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SchematicGameTests {
    private SchematicGameTests() {}

    private static final String FILE = "vlv_shelter.nbt";

    /** Команда выдаёт чертёж с размером и владельцем vlv; имена файлов без приставки не принимаются. */
    @GameTest(template = "empty", batch = "schematic")
    public static void givenByCommand(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h);
        var server = h.getLevel().getServer();
        h.assertTrue(Schematics.files().contains(FILE), "тестовый чертёж распакован: " + Schematics.files());
        h.assertTrue(Schematics.stage(server, FILE) == 2, "фонарь — стадия 2: " + Schematics.stage(server, FILE));
        for (String bad : new String[] {"house.nbt", "../vlv_a.nbt", "vlv_../a.nbt", "vlv_A.nbt", "vlv_a.txt"}) {
            h.assertFalse(Schematics.validName(bad), bad);
        }
        server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "viva admin schematic give @s " + FILE);
        ItemStack s = p.getInventory().items.stream().filter(i -> i.has(AllDataComponents.SCHEMATIC_FILE)).findFirst().orElse(ItemStack.EMPTY);
        h.assertTrue("vlv".equals(s.get(AllDataComponents.SCHEMATIC_OWNER)), "владелец");
        h.assertTrue(new Vec3i(5, 5, 5).equals(s.get(AllDataComponents.SCHEMATIC_BOUNDS)), "размер: " + s.get(AllDataComponents.SCHEMATIC_BOUNDS));
        h.succeed();
    }

    /** Пушка строит чертёж vlv: кто его поставил, она не спрашивает. Блоки — из творческого ящика. */
    @GameTest(template = "wheels", batch = "schematic_cannon", timeoutTicks = 4000)
    public static void cannonBuilds(GameTestHelper h) {
        BlockPos anchor = h.absolutePos(new BlockPos(6, 1, 6)), cannon = new BlockPos(2, 1, 2);
        h.setBlock(cannon, AllBlocks.SCHEMATICANNON.getDefaultState());
        h.setBlock(cannon.west(), AllBlocks.CREATIVE_CRATE.getDefaultState());
        ItemStack s = Schematics.item(h.getLevel(), FILE);
        s.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
        s.set(AllDataComponents.SCHEMATIC_ANCHOR, anchor);
        SchematicannonBlockEntity be = (SchematicannonBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(cannon));
        be.inventory.setStackInSlot(0, s);
        var want = SchematicItem.loadSchematic(h.getLevel(), s);
        h.runAfterDelay(5, () -> be.state = SchematicannonBlockEntity.State.RUNNING);
        h.succeedWhen(() -> {
            h.assertTrue(want.filterBlocks(anchor, SchematicItem.getSettings(s), Blocks.OAK_LOG).stream()
                    .allMatch(b -> h.getLevel().getBlockState(b.pos()).is(Blocks.OAK_LOG)), "столбы: " + be.statusMsg);
            h.assertTrue(h.getLevel().getBlockState(anchor.offset(2, 4, 2)).is(Blocks.SPRUCE_SLAB), "крыша: " + be.statusMsg);
            h.assertTrue(h.getLevel().getBlockState(anchor.offset(2, 3, 2)).is(Blocks.LANTERN), "фонарь: " + be.statusMsg);
        });
    }
}
