package dev.rezus.vivacore.client;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.builder.Builder;
import dev.rezus.vivacore.builder.Notes;
import dev.rezus.vivacore.builder.Paper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/**
 * Бумага строителя: слева — чей дом и записка, справа — галочки или что доделать, внизу подпись и печать. Лист рисуется в
 * своём размере и ужимается, если не влезает: длинная записка и крупный масштаб интерфейса.
 */
final class PaperScreen extends Screen {
    private static final int W = 372, PAD = 22, GAP = 16, LINE = 10, SEAL = 48;
    private static final int INK = 0xFF3F2A17, SOFT = 0xFF8A6A43, GOOD = 0xFF3F6B22;

    private final Paper paper;

    PaperScreen(Paper paper) {
        super(Component.translatable(paper.kind().key("")));
        this.paper = paper;
    }

    static ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "paper/" + name);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        int h = content(g, false);
        float k = Math.min(1f, Math.min((width - 4f) / W, (height - 4f) / h));
        double px = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
        // целое число пикселей экрана на точку: иначе у шрифта и листа видны швы
        if (k < 1) k = (float) (Math.max(1, Math.floor(k * px)) / px);
        g.pose().pushPose();
        g.pose().translate((int) ((width - W * k) / 2), (int) ((height - h * k) / 2), 0);
        g.pose().scale(k, k, 1);
        g.blitSprite(sprite("sheet"), 0, 0, W, h);
        content(g, true);
        g.pose().popPose();
    }

    /** Рисует (или только меряет) бумагу. @return высота листа */
    private int content(GuiGraphics g, boolean draw) {
        Paper p = paper;
        String kind = p.kind().id;
        boolean home = p.kind() == Paper.Kind.HOME;
        int y = 18;
        Component head = p.heading();
        if (draw) {
            g.pose().pushPose();
            g.pose().translate(W / 2f, y, 0);
            g.pose().scale(1.6f, 1.6f, 1);
            g.drawString(font, head, -font.width(head) / 2, 0, INK, false);
            g.pose().popPose();
        }
        y += 17;
        if (!p.stamped()) y = center(g, draw, Component.translatable("vivacore.paper." + kind + ".almost"), y, W - 2 * PAD - 20) + 2;
        if (draw) g.fill(PAD + 40, y, W - PAD - 40, y + 1, 0x808A6A43);
        y += 6;

        int leftW = (W - 2 * PAD - GAP) * 45 / 100, rightX = PAD + leftW + GAP, rightW = W - PAD - rightX;
        int l = y;
        switch (p.kind()) {
            case HOME -> {
                l = field(g, draw, "vivacore.paper.home.name", p.title(), l, leftW);
                l = field(g, draw, "vivacore.paper.home.residents", names(), l, leftW);
                if (p.stamped()) l = field(g, draw, "vivacore.paper.home.quality", Component.translatable("vivacore.paper.home.quality." + p.quality()), l, leftW);
            }
            case BUILDING -> {
                l = field(g, draw, "vivacore.paper.building.what", p.title(), l, leftW);
                if (!p.names().isEmpty()) l = field(g, draw, "vivacore.paper.building.who", names(), l, leftW);
            }
            case MOVE_IN -> {
                l = field(g, draw, "vivacore.paper.move_in.where", p.title(), l, leftW);
                l = field(g, draw, "vivacore.paper.move_in.who", Component.translatable("vivacore.paper.move_in.who.secret"), l, leftW);
            }
        }
        if (!p.note().isEmpty()) {
            l = text(g, draw, Component.translatable("vivacore.paper.note"), PAD, l, leftW, SOFT);
            l = text(g, draw, Notes.text(p.note()).copy().withStyle(Style.EMPTY.withItalic(true)), PAD, l, leftW, INK) + 5;
        }

        int r = y;
        if (!p.stamped()) r = text(g, draw, Component.translatable("vivacore.paper.almost.list"), rightX, r, rightW, SOFT) + 3;
        for (int i = 0; i < p.kind().checks.size(); i++) {
            boolean on = p.marked(i);
            // «нет» на бумаге с печатью есть только у дома; на возвращённой — лишь то, что доделать
            if (p.stamped() ? !on && !home : on) continue;
            String key = p.kind().key("check." + p.kind().checks.get(i)) + (on ? ".yes" : p.stamped() ? ".no" : ".todo");
            if (draw) g.blitSprite(sprite(on ? "yes" : "no"), rightX, r - 1, 9, 9);
            r = text(g, draw, Component.translatable(key), rightX + 14, r, rightW - 14, on ? INK : p.stamped() ? SOFT : INK) + 3;
        }

        y = Math.max(l, r) + 2;
        if (draw) g.fill(PAD + 40, y, W - PAD - 40, y + 1, 0x808A6A43);
        y += 7;
        int footW = p.stamped() ? W - 2 * PAD - SEAL - 12 : W - 2 * PAD;
        int f = y;
        f = text(g, draw, Component.translatable(p.stamped() ? p.kind().key("stamped") : "vivacore.paper.almost.end"), PAD, f, footW, p.stamped() ? GOOD : INK) + 4;
        f = text(g, draw, Component.translatable("vivacore.paper.signed", Builder.name()), PAD, f, footW, SOFT);
        if (p.stamped()) {
            if (draw) g.blitSprite(sprite("seal"), W - PAD - SEAL, y - 9, SEAL, SEAL);
            f = Math.max(f, y - 9 + SEAL);
        }
        return f + 14;
    }

    private Component names() {
        return Component.literal(String.join(", ", paper.names()));
    }

    private int field(GuiGraphics g, boolean draw, String key, Component value, int y, int w) {
        y = text(g, draw, Component.translatable(key), PAD, y, w, SOFT);
        return text(g, draw, value, PAD, y, w, INK) + 5;
    }

    private int text(GuiGraphics g, boolean draw, Component text, int x, int y, int w, int color) {
        for (FormattedCharSequence line : font.split(text, w)) {
            if (draw) g.drawString(font, line, x, y, color, false);
            y += LINE;
        }
        return y;
    }

    private int center(GuiGraphics g, boolean draw, Component text, int y, int w) {
        for (FormattedCharSequence line : font.split(text, w)) {
            if (draw) g.drawString(font, line, (W - font.width(line)) / 2, y, INK, false);
            y += LINE;
        }
        return y;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        onClose();
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
