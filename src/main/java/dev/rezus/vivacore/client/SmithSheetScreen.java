package dev.rezus.vivacore.client;

import dev.rezus.vivacore.village.VillageNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Лист для кузнеца: семь вопросов ({@code vivacore.smith.sheet.1–7}), под каждым — подсказка серым, пока пусто. «Отдать лист» — когда заполнены все;
 * закрыл как угодно — записанное сохранит сервер. Не помещается на экран — колесо и Tab.
 */
public final class SmithSheetScreen extends Screen {
    private static final TabletTheme T = TabletTheme.WARM;
    private static final int PAD = 8, FRAME = 11, ROW = 31, BTN = 18, HEAD = 18, FOOT = 26;

    private final boolean closed;
    private final List<String> answers;
    private final List<EditBox> boxes = new ArrayList<>();
    private int left, top, w, h, scroll;
    private boolean sent;
    private Component warn = Component.empty();

    private SmithSheetScreen(VillageNetwork.Sheet s) {
        super(Component.translatable("vivacore.smith.sheet"));
        closed = s.closed();
        answers = new ArrayList<>(s.answers());
    }

    public static void show(VillageNetwork.Sheet s) {
        Minecraft.getInstance().setScreen(new SmithSheetScreen(s));
    }

    @Override
    protected void init() {
        w = Math.min(380, width - 2 * FRAME - 4);
        h = Math.min(HEAD + answers.size() * ROW + FOOT + BTN + PAD, height - 2 * FRAME - 4);
        left = (width - w) / 2;
        top = (height - h) / 2;
        boxes.clear();
        for (int i = 0; i < answers.size(); i++) {
            int n = i;
            EditBox b = new EditBox(font, left + PAD + 4, 0, w - 2 * PAD - 12, 10, Component.translatable("vivacore.smith.sheet." + (i + 1)));
            b.setBordered(false);
            b.setMaxLength(VillageNetwork.ANSWER);
            b.setValue(answers.get(i));
            b.moveCursorToStart(false);
            b.setHint(Component.translatable("vivacore.smith.sheet." + (i + 1) + ".hint").withColor(T.dim & 0xFFFFFF));
            b.setTextColor(T.text);
            b.setTextColorUneditable(T.dim);
            b.setEditable(!closed);
            b.setResponder(v -> {
                answers.set(n, v);
                warn = Component.empty();
            });
            boxes.add(addRenderableWidget(b));
        }
        int half = (w - 2 * PAD - 4) / 2, y = top + h - PAD - BTN;
        if (!closed) addRenderableWidget(new BuilderFormScreen.FormButton(left + PAD, y, half, BTN, Component.translatable("vivacore.smith.sheet.give"), () -> false, this::give));
        addRenderableWidget(new BuilderFormScreen.FormButton(closed ? left + PAD : left + PAD + half + 4, y, closed ? w - 2 * PAD : half, BTN,
                Component.translatable("vivacore.smith.sheet.later"), () -> false, this::onClose));
        place();
    }

    private int viewTop() {
        return top + HEAD;
    }

    private int viewBottom() {
        return top + h - PAD - BTN - FOOT;
    }

    /** Расставить строки с учётом прокрутки; что не видно — не нажать. */
    private void place() {
        scroll = Mth.clamp(scroll, 0, Math.max(0, answers.size() * ROW - (viewBottom() - viewTop())));
        for (int i = 0; i < boxes.size(); i++) {
            int y = viewTop() + i * ROW - scroll + 14;
            boxes.get(i).setY(y);
            boxes.get(i).visible = y >= viewTop() && y + 12 <= viewBottom();
        }
    }

    private void give() {
        String empty = IntStream.range(0, answers.size()).filter(i -> answers.get(i).isBlank()).mapToObj(i -> String.valueOf(i + 1)).collect(Collectors.joining(", "));
        if (!empty.isEmpty()) {
            warn = Component.translatable("vivacore.smith.sheet.empty", empty);
            return;
        }
        send(true);
        onClose();
    }

    private void send(boolean give) {
        if (sent || closed) return;
        sent = true;
        PacketDistributor.sendToServer(new VillageNetwork.SheetBack(List.copyOf(answers), give));
    }

    /** Как бы ни закрыли — Esc, кнопка, смерть, — черновик уходит на сервер. */
    @Override
    public void removed() {
        if (Minecraft.getInstance().getConnection() != null) send(false);
        super.removed();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        T.draw(g, "frame", left - FRAME, top - FRAME, w + 2 * FRAME, h + 2 * FRAME);
        g.drawCenteredString(font, title, left + w / 2, top + 4, T.title);
        g.enableScissor(left, viewTop(), left + w, viewBottom());
        for (int i = 0; i < boxes.size(); i++) {
            int y = viewTop() + i * ROW - scroll;
            g.drawString(font, (i + 1) + ". " + Component.translatable("vivacore.smith.sheet." + (i + 1)).getString(), left + PAD, y + 1, T.title, false);
            T.draw(g, boxes.get(i).isFocused() ? "field_focused" : "field", left + PAD, y + 11, w - 2 * PAD, 15);
        }
        g.disableScissor();
        Component foot = warn.getString().isEmpty() ? Component.translatable("vivacore.smith.sheet.end") : warn;
        int y = viewBottom() + 4;
        for (var line : font.split(foot, w - 2 * PAD)) {
            if (y + 9 > top + h - PAD - BTN) break;
            g.drawString(font, line, left + PAD, y, warn.getString().isEmpty() ? T.dim : 0xFFFF9060, false);
            y += 10;
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll -= (int) (dy * 16);
        place();
        return true;
    }

    /** Tab ведёт по строкам и подкручивает лист к той, где курсор; Enter — следующая строка. */
    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int at = -1;
        for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).isFocused()) at = i;
        boolean back = key == org.lwjgl.glfw.GLFW.GLFW_KEY_TAB && hasShiftDown() || key == org.lwjgl.glfw.GLFW.GLFW_KEY_UP;
        boolean on = key == org.lwjgl.glfw.GLFW.GLFW_KEY_TAB && !hasShiftDown() || key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || key == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER
                || key == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN;
        int to = at + (on ? 1 : back ? -1 : 0);
        if (at >= 0 && to != at && to >= 0 && to < boxes.size()) {
            if (to * ROW < scroll) scroll = to * ROW;
            if ((to + 1) * ROW > scroll + viewBottom() - viewTop()) scroll = (to + 1) * ROW - (viewBottom() - viewTop());
            place();
            setFocused(boxes.get(to));
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
