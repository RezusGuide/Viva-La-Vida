package dev.rezus.vivacore.missile;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Ракета, боеголовка и снаряд-перехватчик (задача 22, продолжение, п. A). */
public final class MissileRegistry {
    private MissileRegistry() {}

    public static final DeferredHolder<EntityType<?>, EntityType<BallisticMissile>> MISSILE =
            VivaRegistries.ENTITIES.register("ballistic_missile", () -> EntityType.Builder.<BallisticMissile>of(BallisticMissile::new, MobCategory.MISC)
                    .sized(2f, 2f)
                    .clientTrackingRange(32)
                    .updateInterval(1)
                    .fireImmune()
                    .noSave()
                    .noSummon()
                    .build(VivaCore.MOD_ID + ":ballistic_missile"));

    public static final DeferredBlock<WarheadBlock> WARHEAD = VivaRegistries.BLOCKS.register("unexploded_warhead",
            () -> new WarheadBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(-1f, 3_600_000f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(s -> 4)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()
                    .pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> WARHEAD_ITEM = VivaRegistries.ITEMS.registerSimpleBlockItem(WARHEAD);

    /** С Create Big Cannons — снаряд автопушки (вставляется в гильзу CBC), без него — просто предмет. */
    public static final DeferredItem<Item> INTERCEPTOR_ROUND = VivaRegistries.ITEMS.register("interceptor_round",
            () -> ModList.get().isLoaded("createbigcannons") ? dev.rezus.vivacore.compat.CbcCompat.interceptor(new Item.Properties())
                    : new Item(new Item.Properties()));

    public static void init() {}
}
