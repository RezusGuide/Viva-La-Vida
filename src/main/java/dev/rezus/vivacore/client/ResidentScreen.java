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
 * Разговор с жителем (Р3): то же окно, что у старосты ({@link ElderScreen}), портрет — свой у каждого, в заголовке — имя и сердца дружбы.
 * Вопросы — {@code vivacore.resident.ask.<id>} (у кузнеца свои: {@code vivacore.smith.opt.*}), ответ шлётся с номером жителя: окно могли оставить открытым, а он ушёл.
 */
public final class ResidentScreen extends Screen {
    private static final int FRAME = 0xFF8FB85C, BUTTON_H = 18;

    private ResourceLocation portrait;
    private VillageNetwork.ResidentTalk talk;
    private long shownAt = Util.getMillis();
    private final List<Button> buttons = new ArrayList<>();
    private int left, w, size;

    private ResidentScreen(VillageNetwork.ResidentTalk talk) {
        super(talk.title());
        this.talk = talk;
        portrait = VillagePortraits.resident(talk.who());
    }

    public static void show(VillageNetwork.ResidentTalk talk) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof ResidentScreen open) {
            open.talk = talk;
            open.portrait = VillagePortraits.resident(talk.who());
            open.shownAt = Util.getMillis();
            open.rebuildWidgets();
        } else {
            mc.setScreen(new ResidentScreen(talk));
        }
    }

    @Override
    protected void init() {
        w = Mth.clamp(width - 16, 240, 380);
        left = (width - w) / 2;
        size = Math.min(VivaClientConfig.dialogPortraitSize(), height / 3);
        buttons.clear();
        for (String option : talk.options()) {
            add(Component.translatable(option.startsWith("smith.") ? "vivacore." + option : "vivacore.resident.ask." + option), () -> PacketDistributor.sendToServer(new VillageNetwork.ResidentAsk(talk.entity(), option)));
        }
        add(Component.translatable(talk.who().equals("smith") ? "vivacore.smith.opt.bye" : "vivacore.resident.ask.bye"), this::onClose);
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
        ZhivaDialogHud.window(g, font, talk.title(), portrait, FRAME, typed, left, y, w, boxHeight(), size);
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
