package dev.rezus.vivacore.client;

import dev.rezus.vivacore.VivaCore;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * Репутация в деревне изменилась (проверка Батыра 21.12, п. 7): слева вверху на несколько секунд грустный или весёлый
 * смайлик и строка. Номера в «09 Тесты» нет.
 */
public final class ReputationHud {
    private ReputationHud() {}

    private static final long SHOW_MS = 4000;
    private static int delta;
    private static long shownAt;

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((RegisterGuiLayersEvent e) ->
                e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "reputation"), ReputationHud::render));
        gameBus.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            ClientReputationState.value = -1;
            ClientReputationState.magicBlocked = false;
            delta = 0;
        });
    }

    public static void receive(int value, int change, boolean magicBlocked) {
        ClientReputationState.value = value;
        ClientReputationState.magicBlocked = magicBlocked;
        if (change != 0) {
            delta = change;
            shownAt = Util.getMillis();
        }
    }

    /** Уровень по значению — те же пороги, что на сервере (конфиг сервера у клиента тот же по умолчанию). */
    public static Component line() {
        int v = ClientReputationState.value;
        if (v < 0) return null;
        var level = dev.rezus.vivacore.village.Reputation.level(v);
        return Component.translatable("vivacore.tablet.village.reputation", Component.translatable("vivacore.reputation.name." + level.key()), v);
    }

    private static void render(GuiGraphics g, DeltaTracker tracker) {
        Minecraft mc = Minecraft.getInstance();
        if (delta == 0 || mc.player == null || mc.options.hideGui || Util.getMillis() - shownAt > SHOW_MS) return;
        boolean down = delta < 0;
        Component face = Component.literal(down ? "☹" : "☺");
        Component text = Component.translatable(down ? "vivacore.reputation.down" : "vivacore.reputation.up");
        int x = 6, y = 6, w = 26 + mc.font.width(text), color = down ? 0xFFE06A5A : 0xFF7FD06A;
        g.fill(x - 3, y - 3, x + w, y + 15, 0xA0101010);
        g.pose().pushPose();
        g.pose().translate(x, y - 1, 0);
        g.pose().scale(1.6f, 1.6f, 1);
        g.drawString(mc.font, face, 0, 0, color);
        g.pose().popPose();
        g.drawString(mc.font, text, x + 20, y + 3, color);
    }
}
