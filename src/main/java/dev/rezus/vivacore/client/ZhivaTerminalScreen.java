package dev.rezus.vivacore.client;

import dev.rezus.vivacore.knowledge.Tablet;
import dev.rezus.vivacore.zhiva.Zhiva;
import dev.rezus.vivacore.zhiva.ZhivaState;
import dev.rezus.vivacore.zhiva.net.ZhivaNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Экран-терминал устройства имплантирования. Ничего не решает сам: кнопки отправляют просьбу на сервер,
 * сервер присылает новый экран. Страницы сюжета — в планшете ({@link TabletScreen}).
 */
public class ZhivaTerminalScreen extends Screen {
    private static final int WIDTH = 260;

    private final ZhivaNetwork.OpenTerminal data;

    public ZhivaTerminalScreen(ZhivaNetwork.OpenTerminal data) {
        super(Component.translatable("vivacore.zhiva.terminal.title"));
        this.data = data;
    }

    @Override
    protected void init() {
        clearWidgets();
        int cx = width / 2;
        int y = height / 2 + 50; // задача 11: под текст до 8 строк (страницы сюжета — 6–7 строк)

        switch (data.state()) {
            case IMPLANTED -> {
                addRenderableWidget(Button.builder(Component.translatable("vivacore.zhiva.terminal.yes"),
                        b -> request(ZhivaNetwork.Action.REMOVE)).bounds(cx - 85, y, 80, 20).build());
                addRenderableWidget(Button.builder(Component.translatable("vivacore.zhiva.terminal.no"), b -> onClose())
                        .bounds(cx + 5, y, 80, 20).build());
            }
            case REMOVED -> {
                if (data.chip() == Zhiva.ChipStatus.OWN) {
                    addRenderableWidget(Button.builder(Component.translatable("vivacore.zhiva.terminal.insert"),
                            b -> request(ZhivaNetwork.Action.INSERT)).bounds(cx - 85, y, 80, 20).build());
                    addRenderableWidget(Button.builder(Component.translatable("vivacore.zhiva.terminal.no"), b -> onClose())
                            .bounds(cx + 5, y, 80, 20).build());
                } else {
                    closeButton(cx, y);
                }
            }
            case REVEALED -> {
                addRenderableWidget(Button.builder(Component.translatable("vivacore.zhiva.terminal.story"),
                        b -> TabletClient.request(Tablet.PAGE_ZHIVA)).bounds(cx - 85, y, 80, 20).build());
                addRenderableWidget(Button.builder(Component.translatable("vivacore.zhiva.terminal.close"), b -> onClose())
                        .bounds(cx + 5, y, 80, 20).build());
            }
        }
    }

    private void closeButton(int cx, int y) {
        addRenderableWidget(Button.builder(Component.translatable("vivacore.zhiva.terminal.close"), b -> onClose())
                .bounds(cx - 40, y, 80, 20).build());
    }

    private void request(ZhivaNetwork.Action action) {
        PacketDistributor.sendToServer(new ZhivaNetwork.TerminalAction(data.pos(), action));
    }

    private Component body() {
        return switch (data.state()) {
            case IMPLANTED -> Component.translatable("vivacore.zhiva.terminal.confirm_remove").append("\n\n")
                    .append(Component.translatable("vivacore.zhiva.prefix").append(Component.translatable("vivacore.zhiva.terminal.last_words")).withColor(0xD8A24A));
            case REMOVED -> switch (data.chip()) {
                case OWN -> Component.translatable("vivacore.zhiva.terminal.confirm_insert");
                case FOREIGN_ONLY -> Component.translatable("vivacore.zhiva.device.foreign_chip");
                case NONE -> Component.translatable("vivacore.zhiva.terminal.need_chip");
            };
            case REVEALED -> Component.translatable("vivacore.zhiva.terminal.status");
        };
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int cx = width / 2;
        int top = height / 2 - 60;
        g.drawCenteredString(font, title, cx, top, 0x55FFFF);
        int y = top + 28;
        for (FormattedCharSequence line : font.split(body(), WIDTH)) {
            g.drawCenteredString(font, line, cx, y, 0xFFFFFF);
            y += 10;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
