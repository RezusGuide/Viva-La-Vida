package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.knowledge.KnowledgeAccess;
import java.lang.reflect.Method;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/** Curios 9.5.1 (необязательный, рефлексия): неизвестный предмет нельзя надеть в слот аксессуара. Тест 12. */
public final class CuriosCompat {
    private CuriosCompat() {}

    @SuppressWarnings("unchecked")
    public static void init() {
        if (!ModList.get().isLoaded("curios")) return;
        try {
            Class<? extends Event> type = (Class<? extends Event>)
                    Class.forName("top.theillusivec4.curios.api.event.CurioCanEquipEvent");
            Method stack = type.getMethod("getStack");
            Method result = type.getMethod("setEquipResult", TriState.class);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, type, e -> {
                try {
                    if (((LivingEvent) e).getEntity() instanceof Player p
                            && !KnowledgeAccess.allowed(p, (ItemStack) stack.invoke(e))) {
                        result.invoke(e, TriState.FALSE);
                    }
                } catch (ReflectiveOperationException ex) {
                    VivaCore.LOGGER.warn("Viva Core: проверка знания в слоте Curios не сработала: {}", ex.toString());
                }
            });
        } catch (ReflectiveOperationException e) {
            VivaCore.LOGGER.warn("Viva Core: Curios есть, но событие надевания не найдено: {}", e.toString());
        }
    }
}
