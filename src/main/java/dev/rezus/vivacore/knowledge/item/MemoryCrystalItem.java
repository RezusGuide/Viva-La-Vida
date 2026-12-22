package dev.rezus.vivacore.knowledge.item;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeManager;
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
 * «Кристалл памяти» — обмен знаниями. Запись: пустой кристалл в одной руке, предмет из знания — в другой, ПКМ
 * (или /viva knowledge crystal &lt;id&gt;; в задаче 13 — из планшета). Чтение: другой игрок жмёт ПКМ и изучает.
 * У владельца знание остаётся, личная заметка не передаётся.
 */
public final class MemoryCrystalItem extends Item {
    public MemoryCrystalItem(Properties p) {
        super(p);
    }

    public enum Write { OK, NOT_EMPTY, UNKNOWN, ELDER_ONLY, FEAT }

    /** Записать знание игрока в пустой кристалл. */
    public static Write write(ServerPlayer p, ItemStack crystal, Knowledge k) {
        if (crystal.has(VivaRegistries.MEMORY)) return Write.NOT_EMPTY;
        if (!KnowledgeManager.knows(p.getUUID(), k)) return Write.UNKNOWN;
        if (k.elderOnly()) return Write.ELDER_ONLY;
        if (k.kind() == Knowledge.Kind.FEAT) return Write.FEAT;
        crystal.set(VivaRegistries.MEMORY, new MemoryCrystal(k.id(), p.getGameProfile().getName()));
        p.displayClientMessage(Component.translatable("vivacore.knowledge.crystal.written", k.title()), true);
        return Write.OK;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(VivaRegistries.MEMORY);
    }

    @Override
    public Component getName(ItemStack stack) {
        MemoryCrystal m = stack.get(VivaRegistries.MEMORY);
        return m == null ? super.getName(stack)
                : Component.translatable("item.vivacore.memory_crystal.of", KnowledgeItems.title(m.knowledge()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        MemoryCrystal m = stack.get(VivaRegistries.MEMORY);
        if (m == null) {
            lines.add(Component.translatable("item.vivacore.memory_crystal.empty").withStyle(ChatFormatting.GRAY));
        } else {
            if (!m.author().isEmpty()) {
                lines.add(Component.translatable("item.vivacore.memory_crystal.author", m.author()).withStyle(ChatFormatting.GRAY));
            }
            lines.add(Component.translatable("item.vivacore.memory_crystal.use").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p) {
            MemoryCrystal m = stack.get(VivaRegistries.MEMORY);
            if (m != null) {
                if (KnowledgeItems.study(p, m.knowledge())) {
                    if (VivaConfig.knowledgeCrystalConsumed()) stack.consume(1, p);
                    else stack.remove(VivaRegistries.MEMORY);
                }
            } else {
                writeFromOtherHand(p, stack, hand);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void writeFromOtherHand(ServerPlayer p, ItemStack crystal, InteractionHand hand) {
        ItemStack other = p.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        for (Knowledge k : KnowledgeManager.index(p.server).about(other.getItem())) {
            if (write(p, crystal, k) == Write.OK) return;
        }
        p.displayClientMessage(Component.translatable("vivacore.knowledge.crystal.hold_item"), true);
    }
}
