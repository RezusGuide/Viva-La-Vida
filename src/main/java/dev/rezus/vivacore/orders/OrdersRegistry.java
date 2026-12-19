package dev.rezus.vivacore.orders;

import dev.rezus.vivacore.VivaRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Доска заказов, посылка и прогресс игрока. */
public final class OrdersRegistry {
    private OrdersRegistry() {}

    /** Не ломается и не двигается, как коренная порода: ставят и убирают командой или в творческом режиме. */
    public static final DeferredBlock<OrderBoardBlock> BOARD = VivaRegistries.BLOCKS.register("order_board",
            () -> new OrderBoardBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(-1f, 3600000f).noLootTable()
                    .sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> BOARD_ITEM = VivaRegistries.ITEMS.registerSimpleBlockItem(BOARD);
    public static final DeferredItem<ParcelItem> PARCEL = VivaRegistries.ITEMS.register("parcel",
            () -> new ParcelItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<OrderProgress>> PROGRESS = VivaRegistries.ATTACHMENTS.register("orders",
            () -> AttachmentType.builder(() -> OrderProgress.EMPTY).serialize(OrderProgress.CODEC).copyOnDeath().build());

    public static void init() {}
}
