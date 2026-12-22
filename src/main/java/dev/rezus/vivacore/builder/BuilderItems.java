package dev.rezus.vivacore.builder;

import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.client.PaperClient;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Бланк и печать (работают только у строителя) и сама бумага: читается ПКМ, вешается на стену. */
public final class BuilderItems {
    private BuilderItems() {}

    /** Что написано на бумаге. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Paper>> CONTENT = VivaRegistries.DATA_COMPONENTS.register("paper",
            () -> DataComponentType.<Paper>builder().persistent(Paper.CODEC).networkSynchronized(Paper.STREAM_CODEC).cacheEncoding().build());

    public static final DeferredBlock<PaperBlock> PAPER_BLOCK = VivaRegistries.BLOCKS.register("builder_paper",
            () -> new PaperBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SAND).instabreak().noCollission().noOcclusion().noLootTable()
                    .sound(SoundType.WOOL).pushReaction(PushReaction.DESTROY)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PaperBlock.Entity>> PAPER_ENTITY = VivaRegistries.BLOCK_ENTITIES.register("builder_paper",
            () -> BlockEntityType.Builder.of(PaperBlock.Entity::new, PAPER_BLOCK.get()).build(null));

    public static final DeferredItem<Item> BLANK = VivaRegistries.ITEMS.register("builder_blank", () -> new Blank(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> STAMP = VivaRegistries.ITEMS.register("builder_stamp", () -> new Stamp(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> PAPER = VivaRegistries.ITEMS.register("builder_paper", () -> new PaperItem(new Item.Properties().stacksTo(1)));

    public static List<Supplier<? extends Item>> all() {
        return List.of(BLANK, STAMP);
    }

    public static void init() {}

    /** Бланк: ПКМ у дома — заполнить, Shift + ПКМ — список заявок. */
    private static final class Blank extends Item {
        Blank(Properties p) {
            super(p);
        }

        private static void open(Player player) {
            if (!(player instanceof ServerPlayer p)) return;
            if (p.isSecondaryUseActive()) Requests.open(p);
            else Papers.openBlank(p);
        }

        /** Раньше блока: у дома под прицелом дверь или сундук. */
        @Override
        public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
            if (ctx.getPlayer() == null) return InteractionResult.PASS;
            open(ctx.getPlayer());
            return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            open(player);
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.vivacore.builder_blank.use").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("item.vivacore.builder_blank.list").withStyle(ChatFormatting.GRAY));
        }
    }

    private static final class Stamp extends Item {
        Stamp(Properties p) {
            super(p);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.vivacore.builder_stamp.use").withStyle(ChatFormatting.GRAY));
        }
    }

    private static final class PaperItem extends BlockItem {
        PaperItem(Properties p) {
            super(PAPER_BLOCK.get(), p);
        }

        @Override
        public String getDescriptionId(ItemStack stack) {
            Paper paper = stack.get(CONTENT.get());
            return paper == null ? "item.vivacore.builder_paper" : paper.kind().key("");
        }

        @Override
        public String getDescriptionId() {
            return getOrCreateDescriptionId();
        }

        /** Читать — в воздух; о стену — повесить (BlockItem). */
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level.isClientSide && stack.get(CONTENT.get()) instanceof Paper paper) PaperClient.read(paper);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        /** Не стена — читаем, а не ставим. */
        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            if (ctx.getItemInHand().get(CONTENT.get()) == null || ctx.getClickedFace().getAxis().isVertical()) return InteractionResult.PASS;
            return super.useOn(ctx);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            Paper paper = stack.get(CONTENT.get());
            if (paper == null) return;
            lines.add(paper.title().copy().withStyle(ChatFormatting.WHITE));
            lines.add(paper.heading().copy().withStyle(paper.stamped() ? ChatFormatting.GOLD : ChatFormatting.GRAY));
            lines.add(Component.translatable("item.vivacore.builder_paper.use").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
