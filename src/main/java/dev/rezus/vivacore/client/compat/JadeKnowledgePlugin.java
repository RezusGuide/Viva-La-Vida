package dev.rezus.vivacore.client.compat;

import dev.rezus.vivacore.client.KnowledgeClient;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.item.ItemEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/** Jade: вместо неизвестного блока, моба или лежащего предмета — «???». Класс грузит сам Jade, без него не нужен. */
@WailaPlugin
public final class JadeKnowledgePlugin implements IWailaPlugin {
    /** Поздний порядок — после строк, которые добавили остальные моды. */
    private static final int LAST = 100_000;

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addTooltipCollectedCallback(LAST, (root, accessor) -> {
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
        });
    }
}
