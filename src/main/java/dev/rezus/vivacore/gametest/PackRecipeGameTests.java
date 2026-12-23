package dev.rezus.vivacore.gametest;

import dev.rezus.vivacore.VivaCore;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Рецепты, которые наш датапак меняет у чужих модов: на полной сборке их мог бы перебить другой датапак. В dev модов нет — пропуск. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public class PackRecipeGameTests {
    static final List<String> IMPLANTS = List.of("sandevistan", "mantis_blades", "cyberdeck", "second_heart", "zetatech_berserk", "gorilla_arms",
            "projectile_launch_system", "carapace", "optical_camo", "sandevistan_apogee");

    /** У каждого импланта ровно один рецепт, и в нём есть деталь машин ОРИОНа (предмет vivacore). */
    @GameTest(template = "empty", batch = "pack_implants")
    public static void implantRecipesNeedOurParts(GameTestHelper h) {
        if (!ModList.get().isLoaded("chromeware")) {
            h.succeed();
            return;
        }
        List<String> bad = new ArrayList<>();
        for (String name : IMPLANTS) {
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("chromeware", name));
            if (item == Items.AIR) {
                bad.add(name + ": нет предмета");
                continue;
            }
            var recipes = h.getLevel().getRecipeManager().getRecipes().stream()
                    .filter(r -> r.value().getResultItem(h.getLevel().registryAccess()).is(item)).toList();
            // весь рецепт текстом: у сборки по шагам (sequenced_assembly) детали лежат внутри шагов, getIngredients их не отдаёт
            boolean ours = recipes.size() == 1 && net.minecraft.world.item.crafting.Recipe.CODEC
                    .encodeStart(h.getLevel().registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE), recipes.getFirst().value())
                    .result().map(Object::toString).orElse("").replace("\"id\":\"vivacore:", "").contains("\"vivacore:");
            if (!ours) bad.add(name + ": " + recipes.stream().map(r -> r.id() + " " + r.value().getType()).toList());
        }
        h.assertTrue(bad.isEmpty(), "рецепты имплантов: " + bad);
        h.succeed();
    }

    /** Моб в воде спрашивает клетку вне поиска пути (так делает MoveControl, когда он пятится): Improved Mobs на этом ронял сервер. */
    @GameTest(template = "empty", batch = "pack_swim")
    public static void swimCellWithoutMob(GameTestHelper h) {
        var at = new net.minecraft.core.BlockPos(1, 1, 1);
        h.setBlock(at, net.minecraft.world.level.block.Blocks.WATER);
        var drowned = net.minecraft.world.entity.EntityType.DROWNED.create(h.getLevel());
        drowned.moveTo(h.absolutePos(at).getBottomCenter());
        var type = new net.minecraft.world.level.pathfinder.SwimNodeEvaluator(false).getPathType(drowned, h.absolutePos(at));
        h.setBlock(at, net.minecraft.world.level.block.Blocks.AIR);
        h.assertTrue(type != null, "тип клетки: " + type);
        h.succeed();
    }
}
