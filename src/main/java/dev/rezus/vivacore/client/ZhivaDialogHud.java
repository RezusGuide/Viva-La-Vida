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

    /** Одна картинка на все поводы и оба облика (временная, от Батыра); файла нет — портреты по поводам. */
    private static final ResourceLocation ALL = ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "textures/gui/zhiva/all.png");

    static ResourceLocation portrait(String look, String occasion) {
        if (Minecraft.getInstance().getResourceManager().getResource(ALL).isPresent()) return ALL;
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
            // открыто окно (староста, терминал, планшет) — реплика подождёт, чтобы её увидели
            if (mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen)) return;
            current = QUEUE.poll();
            shownAt = now;
            if (current == null) return;
        }
        Font font = mc.font;
        int size = VivaClientConfig.dialogPortraitSize(), boxW = Math.min(g.guiWidth() - 20, 320);
        String full = current.text.getString();
        int shown = cps == 0 ? full.length() : (int) Math.min(full.length(), (now - shownAt) * cps / 1000L);
        // сверху: внизу чат, в центре прицел
        int x = (g.guiWidth() - boxW) / 2, y = VivaClientConfig.dialogTop();
        boolean old = mc.player.getData(VivaRegistries.ZHIVA_BOND).oldLook();
        String look = dev.rezus.vivacore.zhiva.ZhivaCloseness.look(mc.player.getData(VivaRegistries.ZHIVA).state(), old);
        int frame = "after".equals(look) ? 0xFF4FD2E0 : 0xFFD8A24A;
        Component typed = Component.literal(full.substring(0, shown)).withStyle(current.text.getStyle());
        window(g, font, Component.translatable("vivacore.zhiva.dialog.name"), portrait(look, current.occasion), frame, typed, x, y, boxW,
                height(font, typed, boxW, size), size);
    }

    private static final int PAD = 6;

    /** Высота окна под этот текст. */
    static int height(Font font, Component text, int boxW, int size) {
        return Math.max(size, 12 + font.split(text, boxW - size - PAD * 3).size() * (font.lineHeight + 1)) + PAD * 2;
    }

    /** Окно реплики: рамка, портрет, имя и напечатанное. Общее для Живы и старосты деревни. */
    static void window(GuiGraphics g, Font font, Component name, ResourceLocation portrait, int frame, Component typed,
                       int x, int y, int boxW, int boxH, int size) {
        List<FormattedCharSequence> lines = font.split(typed, boxW - size - PAD * 3);
        g.fill(x, y, x + boxW, y + boxH, 0xC0101418);
        g.renderOutline(x, y, boxW, boxH, frame);
        g.blit(portrait, x + PAD, y + PAD, 0, 0, size, size, size, size);
        g.renderOutline(x + PAD - 1, y + PAD - 1, size + 2, size + 2, frame);
        int tx = x + size + PAD * 2, ty = y + PAD;
        g.drawString(font, name, tx, ty, frame);
        ty += 12;
        for (FormattedCharSequence l : lines) {
            g.drawString(font, l, tx, ty, 0xFFEFEFEF);
            ty += font.lineHeight + 1;
        }
    }
}
