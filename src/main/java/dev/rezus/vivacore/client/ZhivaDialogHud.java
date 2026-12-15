package dev.rezus.vivacore.client;

import dev.rezus.vivacore.VivaClientConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * Реплика Живы окном визуальной новеллы (задача 19, п. 12; номера в «09 Тесты» нет): портрет слева, текст печатается
 * по буквам, окно уходит само. Не перехватывает мышь и клавиши — игра идёт. Портрет — по поводу реплики:
 * {@code textures/gui/zhiva/<before|after>/<повод>.png}; «after» — после правды (REVEALED), если игрок не выбрал старый
 * облик (attachment vivacore:zhiva_bond, {@code /viva zhiva look old|new}). Нет картинки повода — берётся neutral.
 * Картинки-заглушки рисует {@code python art/zhiva/make_portraits.py}; настоящие кладутся поверх с теми же именами.
 */
public final class ZhivaDialogHud {
    private ZhivaDialogHud() {}

    private record Line(String occasion, Component text) {}

    private static final Deque<Line> QUEUE = new ArrayDeque<>();
    private static Line current;
    private static long shownAt;

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((RegisterGuiLayersEvent e) ->
                e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "zhiva_dialog"), ZhivaDialogHud::render));
        gameBus.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            QUEUE.clear();
            current = null;
        });
    }

    public static void show(String occasion, Component text) {
        if (!VivaClientConfig.dialogEnabled()) return;
        QUEUE.add(new Line(occasion, text));
    }

    static ResourceLocation portrait(String look, String occasion) {
        ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "textures/gui/zhiva/" + look + "/" + occasion + ".png");
        if (Minecraft.getInstance().getResourceManager().getResource(rl).isPresent()) return rl;
        return ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "textures/gui/zhiva/" + look + "/neutral.png");
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        long now = Util.getMillis();
        int cps = VivaClientConfig.dialogCharsPerSecond();
        if (current != null) {
            int len = current.text.getString().length();
            long typing = cps == 0 ? 0 : len * 1000L / cps;
            if (now - shownAt > typing + VivaClientConfig.dialogSeconds() * 1000L) current = null;
        }
        if (current == null) {
            current = QUEUE.poll();
            shownAt = now;
            if (current == null) return;
        }
        Font font = mc.font;
        int size = VivaClientConfig.dialogPortraitSize(), pad = 6;
        int boxW = Math.min(g.guiWidth() - 20, 320), textW = boxW - size - pad * 3;
        String full = current.text.getString();
        int shown = cps == 0 ? full.length() : (int) Math.min(full.length(), (now - shownAt) * cps / 1000L);
        List<FormattedCharSequence> lines = font.split(Component.literal(full.substring(0, shown)).withStyle(current.text.getStyle()), textW);
        int boxH = Math.max(size, 12 + lines.size() * (font.lineHeight + 1)) + pad * 2;
        // сверху: внизу чат, в центре прицел
        int x = (g.guiWidth() - boxW) / 2, y = VivaClientConfig.dialogTop();
        boolean old = mc.player.getData(VivaRegistries.ZHIVA_BOND).oldLook();
        String look = dev.rezus.vivacore.zhiva.ZhivaCloseness.look(mc.player.getData(VivaRegistries.ZHIVA).state(), old);
        int frame = "after".equals(look) ? 0xFF4FD2E0 : 0xFFD8A24A;
        g.fill(x, y, x + boxW, y + boxH, 0xC0101418);
        g.renderOutline(x, y, boxW, boxH, frame);
        g.blit(portrait(look, current.occasion), x + pad, y + pad, 0, 0, size, size, size, size);
        g.renderOutline(x + pad - 1, y + pad - 1, size + 2, size + 2, frame);
        int tx = x + size + pad * 2, ty = y + pad;
        g.drawString(font, Component.translatable("vivacore.zhiva.dialog.name"), tx, ty, frame);
        ty += 12;
        for (FormattedCharSequence l : lines) {
            g.drawString(font, l, tx, ty, 0xFFEFEFEF);
            ty += font.lineHeight + 1;
        }
    }
}
