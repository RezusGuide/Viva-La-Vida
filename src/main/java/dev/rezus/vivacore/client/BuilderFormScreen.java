package dev.rezus.vivacore.client;

import dev.rezus.vivacore.builder.BuilderNetwork;
import dev.rezus.vivacore.builder.HouseScan;
import dev.rezus.vivacore.builder.Notes;
import dev.rezus.vivacore.builder.Paper;
import dev.rezus.vivacore.builder.Papers;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Бланк строителя: вид бумаги, жильцы, название, галочки, записка, «Поставить печать» или «Почти. Вернуть». Подсказки осмотра
 * ничего не решают. Проверяет всё сервер ({@link Papers}).
 */
final class BuilderFormScreen extends Screen {
    private static final TabletTheme T = TabletTheme.WARM;
    private static final int PAD = 4, FRAME = 11, ROW = 12, BTN = 18, NOTE_H = 34, COUNTER = 11;

    private final BuilderNetwork.Form data;
    private Paper.Kind kind;
    private String target;
    private final Set<UUID> members = new LinkedHashSet<>();
    private int marks;
    private String title, note = "";
    /** Выбрана готовая записка: её имя. */
    @Nullable
    private String ready;
    private boolean picking;
    private double listScroll, noteScroll;

    private int left, top, w, h, colTop, colBottom, leftW, rightX, rightW;

    BuilderFormScreen(BuilderNetwork.Form data) {
        super(Component.translatable("vivacore.paper.blank"));
        this.data = data;
        kind = data.kind();
        target = data.target();
        members.addAll(data.members());
        marks = data.marks();
        title = data.title();
    }

    @Override
    protected void init() {
        w = Math.min(410, width - 2 * FRAME);
        h = Math.min(250, height - 2 * FRAME);
        left = (width - w) / 2;
        top = (height - h) / 2;
        colTop = top + 42;
        colBottom = top + h - PAD - BTN - COUNTER - NOTE_H - 14; // под запиской — счётчик знаков
        leftW = (w - 3 * PAD) * 2 / 5;
        rightX = left + 2 * PAD + leftW;
        rightW = w - 3 * PAD - leftW;

        int bw = (w - 2 * PAD - 12) / 4, x = left + PAD;
        for (Paper.Kind k : Paper.Kind.values()) {
            button(x, top + 6, bw, 16, Component.translatable("vivacore.builder.form.tab." + k.id), () -> kind == k, () -> {
                kind = k;
                if (k != data.kind()) marks = 0;
                listScroll = 0;
                picking = false;
                rebuildWidgets();
            });
            x += bw + 4;
        }
        button(x, top + 6, bw, 16, Component.translatable("vivacore.builder.requests").append(" (" + data.requests() + ")"), () -> false,
                () -> PacketDistributor.sendToServer(new BuilderNetwork.Go(0)));

        if (kind != Paper.Kind.BUILDING) {
            EditBox name = new EditBox(font, left + PAD + 5, colBottom - 12, leftW - 10, 10, Component.translatable("vivacore.paper.home.name"));
            name.setBordered(false);
            name.setMaxLength(Papers.TITLE_MAX);
            name.setValue(title);
            name.setHint(Component.translatable("vivacore.paper.home.name.none").withColor(T.dim & 0xFFFFFF));
            name.setTextColor(T.text);
            name.setResponder(v -> title = v);
            addRenderableWidget(name);
        }
        int noteY = colBottom + 14, side = 100;
        if (ready == null) {
            NoteBox box = new NoteBox(left + PAD, noteY, w - 2 * PAD - side - 4, NOTE_H);
            box.setCharacterLimit(data.noteMax());
            box.setValue(note);
            box.setValueListener(v -> note = v);
            addRenderableWidget(box);
        }
        button(left + w - PAD - side, noteY, side, BTN, Component.translatable("vivacore.builder.button.notes"), () -> picking, () -> {
            picking = !picking;
            noteScroll = 0;
        });
        button(left + w - PAD - side, noteY + BTN + 3, side, BTN, Component.translatable("vivacore.builder.button.own"), () -> ready == null, () -> {
            ready = null;
            picking = false;
            rebuildWidgets();
        });
        int by = top + h - PAD - BTN, half = (w - 2 * PAD - 4) / 2;
        stampButton = button(left + PAD, by, half, BTN, Component.translatable("vivacore.builder.button.stamp"), () -> false, () -> submit(true));
        returnButton = button(left + PAD + half + 4, by, half, BTN, Component.translatable("vivacore.builder.button.return"), () -> false, () -> submit(false));
        refresh();
    }

    private Button stampButton, returnButton;

    private void refresh() {
        boolean filled = switch (kind) {
            case HOME -> !members.isEmpty();
            case BUILDING -> data.works().stream().anyMatch(r -> r.id().equals(target));
            case MOVE_IN -> true;
        };
        returnButton.active = filled;
        stampButton.active = filled && data.stamp() && (kind != Paper.Kind.MOVE_IN || data.walkOk());
    }

    private void submit(boolean stamp) {
        String text = ready != null ? "#" + ready : note.startsWith("#") ? note.substring(1) : note;
        PacketDistributor.sendToServer(new BuilderNetwork.Submit(new Papers.Draft(kind, kind == Paper.Kind.BUILDING ? target : "",
                kind == Paper.Kind.MOVE_IN ? List.of() : List.copyOf(members), title, marks, text, stamp)));
        onClose();
    }

    private Button button(int x, int y, int bw, int bh, Component text, BooleanSupplier on, Runnable press) {
        return addRenderableWidget(new FormButton(x, y, bw, bh, text, on, press));
    }

    // ---------------------------------------------------------------- рисование

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        T.draw(g, "frame", left - FRAME, top - FRAME, w + 2 * FRAME, h + 2 * FRAME);
        HouseScan.Result s = data.scan();
        Component hint = kind == Paper.Kind.MOVE_IN ? data.walkOk() ? Component.translatable("vivacore.builder.walk.ok") : data.walk()
                : Component.translatable("vivacore.builder.scan", s.beds(), s.dark(), s.rooms(),
                        Component.translatable("vivacore.builder.scan." + (s.closed() ? "closed" : "open")));
        g.drawString(font, font.plainSubstrByWidth(hint.getString(), w - 2 * PAD), left + PAD, top + 28, T.title, false);
        if (ready != null) {
            int x = left + PAD, y = colBottom + 14;
            T.draw(g, "field", x, y, w - 2 * PAD - 104, NOTE_H);
            y += 4;
            for (FormattedCharSequence line : font.split(Notes.ready(ready), w - 2 * PAD - 114)) {
                g.drawString(font, line, x + 5, y, T.text, false);
                y += 9;
            }
        }
        g.drawString(font, Component.translatable("vivacore.paper.note"), left + PAD, colBottom + 4, T.dim, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        if (picking) {
            renderReady(g, mx, my);
            return;
        }
        renderPeople(g, mx, my);
        renderChecks(g, mx, my);
    }

    /** Строка списка слева: заголовок, стройка или игрок. */
    private record Entry(Component text, @Nullable UUID player, @Nullable String work, boolean housed) {}

    private List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        if (kind == Paper.Kind.MOVE_IN) return out;
        if (kind == Paper.Kind.BUILDING) {
            out.add(new Entry(Component.translatable("vivacore.paper.building.what"), null, null, false));
            if (data.works().isEmpty()) out.add(new Entry(Component.translatable("vivacore.builder.form.works.none"), null, null, false));
            data.works().forEach(r -> out.add(new Entry(r.title(), null, r.id(), false)));
        }
        out.add(new Entry(Component.translatable(kind == Paper.Kind.HOME ? "vivacore.paper.home.residents" : "vivacore.paper.building.who"), null, null, false));
        if (data.players().isEmpty()) out.add(new Entry(Component.translatable("vivacore.builder.form.players.none"), null, null, false));
        data.players().forEach(p -> out.add(new Entry(Component.literal(p.name()), p.id(), null, p.housed())));
        return out;
    }

    private int listBottom() {
        return kind == Paper.Kind.BUILDING ? colBottom : colBottom - 28;
    }

    private void renderPeople(GuiGraphics g, int mx, int my) {
        int x = left + PAD, y = colTop, bottom = listBottom();
        if (kind != Paper.Kind.BUILDING) {
            g.drawString(font, Component.translatable(kind == Paper.Kind.HOME ? "vivacore.paper.home.name" : "vivacore.paper.move_in.where"), x, bottom + 3, T.dim, false);
            // поле под текстом рисуется до виджета, поэтому только рамкой
            g.renderOutline(x, colBottom - 16, leftW, 16, 0xFF6B7A50);
        }
        List<Entry> all = entries();
        listScroll = Mth.clamp(listScroll, 0, Math.max(0, all.size() * ROW - (bottom - y)));
        g.enableScissor(x, y, x + leftW, bottom);
        int ry = y - (int) listScroll;
        for (Entry e : all) {
            boolean pick = e.player != null || e.work != null;
            boolean on = e.player != null ? members.contains(e.player) : e.work != null && e.work.equals(target);
            boolean hover = pick && mx >= x && mx < x + leftW && my >= Math.max(y, ry) && my < Math.min(bottom, ry + ROW);
            if (pick) box(g, x, ry + 1, on);
            int max = leftW - 14 - (e.housed ? font.width(Component.translatable("vivacore.builder.form.housed")) + 4 : 0);
            g.drawString(font, font.plainSubstrByWidth(e.text.getString(), pick ? max : leftW), x + (pick ? 13 : 0), ry + 2, !pick ? T.dim : on ? T.accent : hover ? T.title : T.text, false);
            if (e.housed) {
                Component t = Component.translatable("vivacore.builder.form.housed");
                g.drawString(font, t, x + leftW - font.width(t) - 1, ry + 2, T.dim, false);
            }
            ry += ROW;
        }
        g.disableScissor();
    }

    private static void box(GuiGraphics g, int x, int y, boolean on) {
        g.fill(x, y, x + 10, y + 10, 0xFF6B7A50);
        g.fill(x + 1, y + 1, x + 9, y + 9, 0xFF1B2412);
        if (on) g.fill(x + 3, y + 3, x + 7, y + 7, T.accent);
    }

    private List<FormattedCharSequence> check(int i) {
        return font.split(Component.translatable(kind.key("check." + kind.checks.get(i)) + ".yes"), rightW - 14);
    }

    private void renderChecks(GuiGraphics g, int mx, int my) {
        int y = colTop;
        for (int i = 0; i < kind.checks.size(); i++) {
            List<FormattedCharSequence> lines = check(i);
            boolean on = (marks >> i & 1) == 1, hover = mx >= rightX && mx < rightX + rightW && my >= y && my < y + lines.size() * 9 + 3;
            box(g, rightX, y, on);
            for (int n = 0; n < lines.size(); n++) g.drawString(font, lines.get(n), rightX + 14, y + 1 + n * 9, on ? T.accent : hover ? T.title : T.text, false);
            y += lines.size() * 9 + 5;
        }
    }

    private void renderReady(GuiGraphics g, int mx, int my) {
        int x = left + PAD, bottom = colBottom, iw = w - 2 * PAD;
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        T.draw(g, "panel", x, colTop - 2, iw, bottom - colTop + 4);
        int total = 0;
        for (String id : Notes.forKind(kind)) total += font.split(Notes.ready(id), iw - 14).size() * 9 + 4;
        noteScroll = Mth.clamp(noteScroll, 0, Math.max(0, total - (bottom - colTop - 4)));
        g.enableScissor(x + 2, colTop + 1, x + iw - 2, bottom - 1);
        int y = colTop + 3 - (int) noteScroll;
        for (String id : Notes.forKind(kind)) {
            List<FormattedCharSequence> lines = font.split(Notes.ready(id), iw - 14);
            boolean hover = my >= y && my < y + lines.size() * 9 + 4 && inColumns(mx, my);
            for (FormattedCharSequence line : lines) {
                g.drawString(font, line, x + 6, y, id.equals(ready) ? T.accent : hover ? T.title : T.text, false);
                y += 9;
            }
            y += 4;
        }
        g.disableScissor();
        g.pose().popPose();
    }

    // ---------------------------------------------------------------- мышь

    private boolean inColumns(double mx, double my) {
        return mx >= left + PAD && mx < left + w - PAD && my >= colTop && my < colBottom;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (inColumns(mx, my)) {
            if (picking) {
                int y = colTop + 3 - (int) noteScroll;
                for (String id : Notes.forKind(kind)) {
                    int rh = font.split(Notes.ready(id), w - 2 * PAD - 14).size() * 9 + 4;
                    if (my >= y && my < y + rh) {
                        ready = id;
                        picking = false;
                        rebuildWidgets();
                        break;
                    }
                    y += rh;
                }
                return true;
            }
            if (mx < left + PAD + leftW && my < listBottom()) {
                List<Entry> all = entries();
                int i = (int) (my - colTop + listScroll) / ROW;
                if (i >= 0 && i < all.size()) {
                    Entry e = all.get(i);
                    if (e.work != null) target = e.work;
                    if (e.player != null && !members.remove(e.player) && (kind != Paper.Kind.HOME || members.size() < data.homeMax())) members.add(e.player);
                    refresh();
                }
                return true;
            }
            if (mx >= rightX) {
                int y = colTop;
                for (int i = 0; i < kind.checks.size(); i++) {
                    int rh = check(i).size() * 9 + 5;
                    if (my >= y && my < y + rh) marks ^= 1 << i;
                    y += rh;
                }
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (inColumns(mx, my)) {
            if (picking) noteScroll -= dy * 14;
            else if (mx < left + PAD + leftW) listScroll -= dy * ROW;
            return true;
        }
        return super.mouseScrolled(mx, my, dx, dy);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Поле записки в цветах планшета. */
    private final class NoteBox extends MultiLineEditBox {
        NoteBox(int x, int y, int bw, int bh) {
            super(BuilderFormScreen.this.font, x, y, bw, bh, Component.translatable("vivacore.builder.form.note.hint"), Component.translatable("vivacore.paper.note"));
        }

        @Override
        protected void renderBackground(GuiGraphics g) {
            T.draw(g, isFocused() ? "field_focused" : "field", getX(), getY(), getWidth(), getHeight());
        }
    }

    static final class FormButton extends Button {
        private final BooleanSupplier on;

        FormButton(int x, int y, int w, int h, Component text, BooleanSupplier on, Runnable press) {
            super(x, y, w, h, text, b -> press.run(), DEFAULT_NARRATION);
            this.on = on;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            String s = !active ? "button_disabled" : on.getAsBoolean() ? "button_pressed" : isHoveredOrFocused() ? "button_hover" : "button";
            T.draw(g, s, getX(), getY(), getWidth(), getHeight());
            renderString(g, net.minecraft.client.Minecraft.getInstance().font, !active ? T.dim : on.getAsBoolean() || isHoveredOrFocused() ? T.title : T.text);
        }
    }
}
