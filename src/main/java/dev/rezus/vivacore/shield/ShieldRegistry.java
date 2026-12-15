package dev.rezus.vivacore.shield;

import dev.rezus.vivacore.VivaRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.EnumMap;
import java.util.Map;

/** Регистрация блоков-щитов (задача 19, п. 4; номера в «09 Тесты» нет). */
public final class ShieldRegistry {
    private ShieldRegistry() {}

    public static final Map<ShieldTier, DeferredBlock<ShieldBlock>> BLOCKS = new EnumMap<>(ShieldTier.class);
    public static final Map<ShieldTier, DeferredItem<BlockItem>> ITEMS = new EnumMap<>(ShieldTier.class);

    static {
        for (ShieldTier tier : ShieldTier.values()) {
            DeferredBlock<ShieldBlock> b = VivaRegistries.BLOCKS.register(tier.id(), () -> new ShieldBlock(
                    BlockBehaviour.Properties.of().mapColor(tier == ShieldTier.SMALL ? MapColor.STONE : MapColor.COLOR_ORANGE)
                            .strength(3.5f, 12f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()
                            .lightLevel(s -> 7), tier));
            BLOCKS.put(tier, b);
            ITEMS.put(tier, VivaRegistries.ITEMS.registerSimpleBlockItem(b));
        }
    }

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShieldBlockEntity>> BLOCK_ENTITY =
            VivaRegistries.BLOCK_ENTITIES.register("shield", () -> BlockEntityType.Builder.of(ShieldBlockEntity::new,
                    BLOCKS.values().stream().map(DeferredBlock::get).toArray(ShieldBlock[]::new)).build(null));

    /** Принудительно загрузить класс до регистрации. */
    public static void init() {
    }
}
