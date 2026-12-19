package dev.rezus.vivacore.client;

import dev.rezus.vivacore.VivaClientConfig;
import dev.rezus.vivacore.village.VillageNetwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Разговор со старостой: то же окно реплики, что у Живы ({@link ZhivaDialogHud#window}), только портрет и рамка свои, а под
 * ним — вопросы. Щелчок по окну показывает фразу целиком. Портрет — {@link VillagePortraits}.
 */
public final class ElderScreen extends Screen {
    private static final int FRAME = 0xFF8FB85C, BUTTON_H = 18;

    private final ResourceLocation portrait = VillagePortraits.elder();
    private VillageNetwork.Talk talk;
    private long shownAt = Util.getMillis();
    private final List<Button> buttons = new ArrayList<>();
    private int left, w, size;

    private ElderScreen(VillageNetwork.Talk talk) {
        super(Component.translatable("vivacore.elder.name"));
        this.talk = talk;
    }

    public static void show(VillageNetwork.Talk talk) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof ElderScreen open) {
            open.talk = talk;
            open.shownAt = Util.getMillis();
            open.rebuildWidgets();
        } else {
            mc.setScreen(new ElderScreen(talk));
        }
    }

    @Override
    protected void init() {
        w = Mth.clamp(width - 16, 240, 380);
        left = (width - w) / 2;
        size = Math.min(VivaClientConfig.dialogPortraitSize(), height / 3);
        buttons.clear();
        for (String option : talk.options()) {
            add(Component.translatable("vivacore.elder.ask." + option), () -> PacketDistributor.sendToServer(new VillageNetwork.Ask(option)));
        }
        add(Component.translatable("vivacore.elder.ask.bye"), this::onClose);
    }

    private void add(Component text, Runnable press) {
        buttons.add(addRenderableWidget(new Reply(text, b -> press.run())));
    }

    private Component line() {
        return talk.line();
    }

    private int boxHeight() {
        return ZhivaDialogHud.height(font, line(), w, size);
    }

    /** Окно и вопросы — вместе по центру по высоте. */
    private int top() {
        return Math.max(4, (height - boxHeight() - 4 - (buttons.size() + 1) / 2 * (BUTTON_H + 2)) / 2);
    }

    private int shown() {
        int cps = VivaClientConfig.dialogCharsPerSecond(), len = line().getString().length();
        return cps == 0 ? len : (int) Math.min(len, (Util.getMillis() - shownAt) * cps / 1000L);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        int y = top(), bw = (w - 4) / 2, by = y + boxHeight() + 4;
        for (int i = 0; i < buttons.size(); i++) {
            buttons.get(i).setRectangle(bw, BUTTON_H, left + i % 2 * (bw + 4), by + i / 2 * (BUTTON_H + 2));
        }
        // окно сразу под всю фразу, чтобы вопросы не прыгали, пока она печатается
        Component typed = Component.literal(line().getString().substring(0, shown()));
        ZhivaDialogHud.window(g, font, title, portrait, FRAME, typed, left, y, w, boxHeight(), size);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        shownAt = 0;
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private final class Reply extends Button {
        Reply(Component text, OnPress press) {
            super(0, 0, 100, BUTTON_H, text, press, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            TabletTheme t = TabletTheme.WARM;
            t.draw(g, isHoveredOrFocused() ? "button_hover" : "button", getX(), getY(), getWidth(), getHeight());
            renderString(g, font, isHoveredOrFocused() ? t.title : t.text);
        }
    }
}
