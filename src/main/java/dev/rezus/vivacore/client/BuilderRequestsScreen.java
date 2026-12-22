package dev.rezus.vivacore.client;

import dev.rezus.vivacore.builder.BuilderNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/** Список заявок строителя: кто, что, где и как давно. Щелчок переносит на место. */
final class BuilderRequestsScreen extends Screen {
    private static final TabletTheme T = TabletTheme.WARM;
    private static final int PAD = 6, FRAME = 11, ROW = 26;

    private final BuilderNetwork.RequestList data;
    private int left, top, w, h;
    private double scroll;

    BuilderRequestsScreen(BuilderNetwork.RequestList data) {
        super(Component.translatable("vivacore.builder.requests"));
        this.data = data;
    }

    @Override
    protected void init() {
        w = Math.min(320, width - 2 * FRAME);
        h = Math.min(Math.max(80, 34 + PAD + data.rows().size() * ROW + foot()), height - 2 * FRAME);
        left = (width - w) / 2;
        top = (height - h) / 2;
    }

    private int foot() {
        return data.homeless().isEmpty() ? 0 : 12;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        T.draw(g, "frame", left - FRAME, top - FRAME, w + 2 * FRAME, h + 2 * FRAME);
        g.drawString(font, title, left + PAD, top + 8, T.title, false);
        if (foot() > 0) {
            String all = Component.translatable("vivacore.builder.requests.homeless", String.join(", ", data.homeless())).getString();
            g.drawString(font, font.plainSubstrByWidth(all, w - 2 * PAD), left + PAD, top + h - PAD - 9, T.dim, false);
        }
        if (data.rows().isEmpty()) {
            g.drawCenteredString(font, Component.translatable("vivacore.builder.requests.none"), left + w / 2, top + h / 2, T.text);
            return;
        }
        Component tip = Component.translatable("vivacore.builder.requests.go");
        g.drawString(font, tip, left + w - PAD - font.width(tip), top + 8, T.dim, false);
        int from = top + 22, to = top + h - PAD - foot();
        scroll = Mth.clamp(scroll, 0, Math.max(0, data.rows().size() * ROW - (to - from)));
        g.enableScissor(left, from, left + w, to);
        int y = from - (int) scroll;
        for (BuilderNetwork.RequestRow r : data.rows()) {
            boolean hover = at(mx, my) == r;
            T.draw(g, hover ? "button_hover" : "button", left + PAD, y, w - 2 * PAD, ROW - 2);
            Component ago = ago(r.minutes());
            g.drawString(font, font.plainSubstrByWidth(r.name() + " · " + r.title().getString(), w - 2 * PAD - 16 - font.width(ago)), left + PAD + 6, y + 4, hover ? T.title : T.text, false);
            g.drawString(font, ago, left + w - PAD - 6 - font.width(ago), y + 4, T.dim, false);
            String where = r.pos().getX() + ", " + r.pos().getY() + ", " + r.pos().getZ() + (r.dimension().equals(Level.OVERWORLD.location()) ? "" : " · " + r.dimension());
            g.drawString(font, where, left + PAD + 6, y + 13, T.dim, false);
            y += ROW;
        }
        g.disableScissor();
    }

    private static Component ago(int minutes) {
        return minutes < 60 ? Component.translatable("vivacore.builder.requests.ago.min", minutes)
                : minutes < 1440 ? Component.translatable("vivacore.builder.requests.ago.hour", minutes / 60)
                : Component.translatable("vivacore.builder.requests.ago.day", minutes / 1440);
    }

    @javax.annotation.Nullable
    private BuilderNetwork.RequestRow at(double mx, double my) {
        int from = top + 22;
        if (mx < left + PAD || mx >= left + w - PAD || my < from || my >= top + h - PAD - foot()) return null;
        int i = (int) (my - from + scroll) / ROW;
        return i >= 0 && i < data.rows().size() ? data.rows().get(i) : null;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        BuilderNetwork.RequestRow r = at(mx, my);
        if (r == null) return super.mouseClicked(mx, my, button);
        PacketDistributor.sendToServer(new BuilderNetwork.Go(r.id()));
        onClose();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll -= dy * ROW;
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
