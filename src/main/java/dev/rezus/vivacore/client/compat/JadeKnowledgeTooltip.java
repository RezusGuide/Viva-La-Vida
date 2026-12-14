package dev.rezus.vivacore.client.compat;

import dev.rezus.vivacore.client.KnowledgeClient;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.item.ItemEntity;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.ui.IBoxElement;

/** Клиентская часть {@link JadeKnowledgePlugin}: подсказка неизвестного — «???». */
final class JadeKnowledgeTooltip {
    private JadeKnowledgeTooltip() {}

    static void hideUnknown(IBoxElement root, Accessor<?> accessor) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        boolean hidden = false;
        if (accessor instanceof BlockAccessor b) {
            hidden = !KnowledgeAccess.allowed(player, b.getBlock());
        } else if (accessor instanceof EntityAccessor e) {
            hidden = e.getEntity() instanceof ItemEntity item
                    ? KnowledgeClient.hidden(item.getItem()) : !KnowledgeAccess.allowed(player, e.getEntity().getType());
        }
        if (!hidden) return;
        root.getTooltip().clear();
        root.getTooltip().add(Knowledge.HIDDEN);
    }
}
