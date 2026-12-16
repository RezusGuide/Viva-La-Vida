package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaCore;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ConcretePowderBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Превращения блоков в мире без рецепта (задача 18): топор обдирает бревно, лопата делает тропинку, сухой бетон
 * застывает в воде, соты вощат медь, медь окисляется. Стадия по рецепту и аудит считают их рецептами «из A — B»:
 * иначе ободранное бревно и бетон получали стадию по рецептам модов (разделочная доска Farmer's Delight — стадия 2,
 * промывка Create — стадия 3). Найдено на полной сборке: /viva admin knowledge dump.
 * Тест: KnowledgeEngineGameTests#worldTransforms.
 */
public final class WorldTransforms {
    private WorldTransforms() {}

    /** Что получается (result) и из чего (needs: варианты каждого «ингредиента»). */
    public record Transform(ResourceLocation id, Item result, List<Item[]> needs) {}

    private static volatile List<Transform> cache;

    public static List<Transform> all() {
        List<Transform> c = cache;
        if (c == null) cache = c = collect();
        return c;
    }

    private static List<Transform> collect() {
        List<Transform> out = new ArrayList<>();
        for (var e : Strip.map().entrySet()) add(out, "strip", e.getValue(), e.getKey());
        for (var e : Flatten.map().entrySet()) add(out, "flatten", e.getValue().getBlock(), e.getKey());
        for (var e : HoneycombItem.WAXABLES.get().entrySet()) add(out, "wax", e.getValue(), e.getKey(), Items.HONEYCOMB);
        for (var e : WeatheringCopper.NEXT_BY_BLOCK.get().entrySet()) add(out, "weather", e.getValue(), e.getKey());
        Field concrete = concreteField();
        if (concrete != null) {
            for (Block b : BuiltInRegistries.BLOCK) {
                if (!(b instanceof ConcretePowderBlock)) continue;
                try {
                    add(out, "water", (Block) concrete.get(b), b);
                } catch (IllegalAccessException ex) {
                    break;
                }
            }
        }
        return List.copyOf(out);
    }

    private static void add(List<Transform> out, String kind, Block result, Block from, Item... extra) {
        Item r = result.asItem();
        Item f = from.asItem();
        if (r == Items.AIR || f == Items.AIR || r == f) return;
        List<Item[]> needs = new ArrayList<>();
        needs.add(new Item[] {f});
        for (Item x : extra) needs.add(new Item[] {x});
        ResourceLocation rid = BuiltInRegistries.ITEM.getKey(r);
        out.add(new Transform(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "world/" + kind + "/" + rid.getNamespace() + "/" + rid.getPath()),
                r, needs));
    }

    /** Поле «во что застывает» у сухого бетона: единственное нестатическое поле типа Block. */
    private static Field concreteField() {
        for (Field f : ConcretePowderBlock.class.getDeclaredFields()) {
            if (f.getType() == Block.class && !Modifier.isStatic(f.getModifiers())) {
                try {
                    f.setAccessible(true);
                    return f;
                } catch (RuntimeException e) {
                    break;
                }
            }
        }
        VivaCore.LOGGER.warn("Viva Core, знания: не нашёл, во что застывает сухой бетон — бетон считается только по рецептам");
        return null;
    }

    /** Доступ к protected static таблице топора — через наследника (объект не создаётся). */
    private static final class Strip extends AxeItem {
        private Strip() {
            super(Tiers.WOOD, new Item.Properties());
        }

        static Map<Block, Block> map() {
            return STRIPPABLES;
        }
    }

    /** То же для лопаты (тропинка). */
    private static final class Flatten extends ShovelItem {
        private Flatten() {
            super(Tiers.WOOD, new Item.Properties());
        }

        static Map<Block, BlockState> map() {
            return FLATTENABLES;
        }
    }
}
