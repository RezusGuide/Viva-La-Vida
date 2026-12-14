package dev.rezus.vivacore.knowledge.item;

import dev.rezus.vivacore.VivaRegistries;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * «Страница знания» — редкая награда FTB Quests. Использовать может любой игрок. Знание — в компоненте
 * {@code vivacore:knowledge} (id файла): /give @s vivacore:knowledge_page[vivacore:knowledge="bread"].
 */
public final class KnowledgePageItem extends Item {
    public KnowledgePageItem(Properties p) {
        super(p);
    }

    public static ItemStack of(String knowledge) {
        ItemStack s = new ItemStack(VivaRegistries.KNOWLEDGE_PAGE.get());
        s.set(VivaRegistries.KNOWLEDGE_ID, knowledge);
        return s;
    }

    @Override
    public Component getName(ItemStack stack) {
        String id = stack.get(VivaRegistries.KNOWLEDGE_ID);
        return id == null ? super.getName(stack) : Component.translatable("item.vivacore.knowledge_page.of", KnowledgeItems.title(id));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(stack.has(VivaRegistries.KNOWLEDGE_ID)
                ? "item.vivacore.knowledge_page.use" : "item.vivacore.knowledge_page.blank").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        String id = stack.get(VivaRegistries.KNOWLEDGE_ID);
        if (id == null) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer p && KnowledgeItems.study(p, id)) stack.consume(1, p);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
