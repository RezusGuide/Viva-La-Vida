package dev.rezus.vivacore.client;

import dev.rezus.vivacore.project.HowMade;
import dev.rezus.vivacore.project.ProjectNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Терминал исследований: слева фазы и вклад, справа — что нужно выбранной фазе. Холодная тема — техника корабля. */
public final class ProjectScreen extends Screen {
    private static final TabletTheme T = TabletTheme.TECH;
    private static final int ROW = 26, LINE = 10, PHASE = 17, BUTTON_W = 50;

    private ProjectNetwork.State data;
    private final List<Button> buttons = new ArrayList<>();
    /** Выбранная фаза; phases().size() — «Старт». */
    private int chosen;
    private int left, top, w, h, sideW, bodyX, bodyW, rowsY;
    private double scroll;
    /** Чем делают каждую строку выбранной фазы ({@link HowMade}); считается, когда фазу открыли. */
    private Map<String, List<Item>> how = Map.of();
    private int howFor = -1;

    private ProjectScreen(ProjectNetwork.State data) {
        super(Component.translatable("vivacore.project.title"));
        this.data = data;
        chosen = now();
    }

    public static void show(ProjectNetwork.State s) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof ProjectScreen open) {
            int before = open.now();
            open.data = s;
            if (open.now() != before) open.chosen = open.now();
            open.rebuildWidgets();
        } else {
            mc.setScreen(new ProjectScreen(s));
        }
    }

    private int now() {
        for (int i = 0; i < data.phases().size(); i++) if (data.phases().get(i).id().equals(data.current())) return i;
        return data.phases().size();
    }

    private boolean start() {
        return chosen >= data.phases().size();
    }

    private String key() {
        return start() ? "start" : data.phases().get(chosen).id();
    }

    @Override
    protected void init() {
        w = Mth.clamp(width - 16, 290, 420);
        h = Mth.clamp(height - 12, 200, 250);
        left = (width - w) / 2;
        top = (height - h) / 2 + 2;
        sideW = 112;
        bodyX = left + 10 + sideW + 4;
        bodyW = left + w - 10 - bodyX;
        rowsY = top + 26 + textLines().size() * LINE + 8;
        if (howFor != chosen && minecraft != null && minecraft.level != null) {
            howFor = chosen;
            how = start() ? Map.of() : HowMade.of(minecraft.level.getRecipeManager(), minecraft.level.registryAccess(),
                    data.phases().get(chosen).rows().stream().map(ProjectNetwork.Row::item).toList());
        }
        buttons.clear();
        if (start()) {
            addRenderableWidget(new TechButton(bodyX + bodyW / 2 - 50, top + h - 44, 100, 20, Component.translatable("vivacore.project.button.start"),
                    data.status() == ProjectNetwork.READY, ProjectNetwork.START));
        } else {
            for (ProjectNetwork.Row r : data.phases().get(chosen).rows()) {
                boolean on = data.status() == ProjectNetwork.OPEN && chosen == now() && r.have() < r.need() && r.carry() > 0;
                buttons.add(addRenderableWidget(new TechButton(0, 0, BUTTON_W, 18, Component.translatable(r.have() >= r.need() ? "vivacore.project.button.full"
                        : "vivacore.project.button.give"), on, r.item())));
            }
        }
        place();
    }

    private List<FormattedCharSequence> textLines() {
        return font.split(Component.translatable("vivacore.project.phase." + key() + ".text"), bodyW - 14);
    }

    private int viewH() {
        return top + h - 16 - rowsY - (belt().isEmpty() ? 0 : belt().size() * LINE + 5);
    }

    /** Про сдачу конвейером — под строками той фазы, что идёт сейчас. */
    private List<FormattedCharSequence> belt() {
        return data.status() == ProjectNetwork.OPEN && chosen == now() ? font.split(Component.translatable("vivacore.project.belt"), bodyW - 14) : List.of();
    }

    private void place() {
        scroll = Mth.clamp(scroll, 0, Math.max(0, buttons.size() * ROW - viewH()));
        for (int i = 0; i < buttons.size(); i++) {
            int y = rowsY + i * ROW - (int) scroll + 3;
            buttons.get(i).setPosition(bodyX + bodyW - 7 - BUTTON_W, y);
            buttons.get(i).visible = y >= rowsY - 1 && y + 18 <= rowsY + viewH() + 2;
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        T.draw(g, "frame", left, top, w, h);
        int pw = font.width(title) + 44;
        T.draw(g, "plaque", (width - pw) / 2, top - 3, pw, 21);
        g.drawCenteredString(font, title, width / 2, top + 4, T.title);
        side(g, mx, my);
        T.draw(g, "panel", bodyX, top + 21, bodyW, h - 36);
        int y = top + 26;
        for (FormattedCharSequence l : textLines()) {
            g.drawString(font, l, bodyX + 7, y, T.dim);
            y += LINE;
        }
        T.draw(g, "line", bodyX + 7, y + 2, bodyW - 14, 3);
        if (start()) {
            String s = data.status() == ProjectNetwork.LAUNCHED ? "launched" : data.status() == ProjectNetwork.READY ? "ready" : "not_ready";
            y += 14;
            for (FormattedCharSequence l : font.split(Component.translatable("vivacore.project.start." + s), bodyW - 20)) {
                g.drawCenteredString(font, l, bodyX + bodyW / 2, y, T.text);
                y += LINE;
            }
            return;
        }
        g.enableScissor(bodyX + 3, rowsY, bodyX + bodyW - 3, rowsY + viewH());
        List<ProjectNetwork.Row> rows = data.phases().get(chosen).rows();
        for (int i = 0; i < rows.size(); i++) row(g, rows.get(i), rowsY + i * ROW - (int) scroll);
        g.disableScissor();
        if (rows.size() * ROW > viewH()) { // есть что листать
            int track = viewH(), size = Math.max(14, track * track / (rows.size() * ROW));
            T.draw(g, "thumb", bodyX + bodyW - 6, rowsY + (int) ((track - size) * scroll / (rows.size() * ROW - track)), 4, size);
        }
        int by = rowsY + viewH() + 4;
        for (FormattedCharSequence l : belt()) {
            g.drawString(font, l, bodyX + 7, by, T.dim);
            by += LINE;
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        ProjectNetwork.Row r = rowAt(mx, my);
        if (r != null) g.renderComponentTooltip(font, tip(r), mx, my);
    }

    /** Строка под курсором; над кнопкой «Сдать» — нет. */
    @Nullable
    private ProjectNetwork.Row rowAt(double mx, double my) {
        if (start() || mx < bodyX + 5 || mx >= bodyX + bodyW - 9 - BUTTON_W || my < rowsY || my >= rowsY + viewH()) return null;
        int i = (int) ((my - rowsY + scroll) / ROW);
        List<ProjectNetwork.Row> rows = data.phases().get(chosen).rows();
        return i < rows.size() ? rows.get(i) : null;
    }

    private List<Component> tip(ProjectNetwork.Row r) {
        List<Component> out = new ArrayList<>();
        out.add(name(r.item()));
        out.add(r.have() >= r.need() ? Component.translatable("vivacore.project.button.full").withStyle(ChatFormatting.GREEN)
                : Component.translatable("vivacore.project.tip.left", r.need() - r.have()).withStyle(ChatFormatting.GOLD));
        List<Item> all = how.getOrDefault(r.item(), List.of());
        // машину, до которой ещё не дошли, по имени не называем
        List<Item> known = visible(r.item()).isEmpty() ? List.of() : all.stream().filter(i -> !KnowledgeClient.hidden(new ItemStack(i)) && !KnowledgeClient.secret(new ItemStack(i))).toList();
        if (all.isEmpty()) out.add(Component.translatable("vivacore.project.tip.none").withStyle(ChatFormatting.GRAY));
        else if (known.isEmpty()) out.add(Component.translatable("vivacore.project.tip.unknown").withStyle(ChatFormatting.GRAY));
        else {
            out.add(Component.translatable("vivacore.project.tip.how").withStyle(ChatFormatting.GRAY));
            for (Item i : known.subList(0, Math.min(4, known.size()))) out.add(Component.literal(" • ").append(i.getDescription()).withStyle(ChatFormatting.WHITE));
            if (KnowledgeClient.canShowRecipes()) out.add(Component.translatable("vivacore.project.tip.click").withStyle(ChatFormatting.DARK_AQUA));
        }
        return out;
    }

    /** Предметы строки, которые игроку уже понятны: у остальных рецепты закрыты. */
    private static List<ItemStack> visible(String item) {
        return stacks(item).stream().filter(s -> !KnowledgeClient.hidden(s) && !KnowledgeClient.secret(s)).toList();
    }

    private void row(GuiGraphics g, ProjectNetwork.Row r, int y) {
        ItemStack icon = icon(r.item());
        g.renderFakeItem(icon, bodyX + 7, y + 4);
        int width = bodyW - BUTTON_W - 42;
        boolean full = r.have() >= r.need();
        String count = r.have() + " / " + r.need();
        String name = name(r.item(), icon).getString();
        int room = width - font.width(count) - 4;
        if (font.width(name) > room) name = font.plainSubstrByWidth(name, room - font.width("…")) + "…";
        g.drawString(font, name, bodyX + 28, y + 4, full ? T.dim : T.text);
        g.drawString(font, count, bodyX + 28 + width - font.width(count), y + 4, full ? T.accent : T.title);
        T.draw(g, "bar", bodyX + 28, y + 15, width, 7);
        int fill = (int) ((width - 4L) * r.have() / r.need());
        if (fill > 1) T.draw(g, "bar_fill", bodyX + 30, y + 17, fill, 3);
    }

    /** Фазы и вклад. */
    private void side(GuiGraphics g, int mx, int my) {
        int x = left + 10, y = top + 21;
        for (int i = 0; i <= data.phases().size(); i++, y += PHASE) {
            boolean last = i == data.phases().size(), done = last ? data.status() == ProjectNetwork.LAUNCHED : data.phases().get(i).done();
            T.draw(g, i == chosen ? "tab_selected" : phaseAt(mx, my) == i ? "tab_hover" : "tab", x, y, sideW, PHASE - 1);
            if (!done && i == now() && data.status() != ProjectNetwork.EARLY) g.drawString(font, "▶", x + 5, y + 4, T.accent);
            else T.draw(g, done ? "gem" : "lock", x + 4, y + 4, 9, 9);
            g.drawString(font, Component.translatable("vivacore.project.phase." + (last ? "start" : data.phases().get(i).id())), x + 17, y + 4,
                    i == now() || i == chosen ? T.title : done ? T.accent : T.dim);
        }
        y += 4;
        T.draw(g, "panel", x, y, sideW, top + h - 15 - y);
        g.drawString(font, Component.translatable("vivacore.project.people"), x + 5, y + 5, T.title);
        int ly = y + 17;
        if (data.people().isEmpty()) {
            for (FormattedCharSequence l : font.split(Component.translatable("vivacore.project.people.none"), sideW - 10)) {
                if (ly + LINE > top + h - 17) break;
                g.drawString(font, l, x + 5, ly, T.dim);
                ly += LINE;
            }
        }
        for (ProjectNetwork.Who p : data.people()) {
            if (ly + LINE > top + h - 17) break;
            String share = p.permille() < 1 ? "<0.1%" : p.permille() / 10 + "." + p.permille() % 10 + "%";
            String name = p.name().isEmpty() ? Component.translatable("vivacore.project.people.auto").getString() : p.name();
            g.drawString(font, font.plainSubstrByWidth(name, sideW - 14 - font.width(share)), x + 5, ly, p.name().isEmpty() ? T.dim : T.text);
            g.drawString(font, share, x + sideW - 5 - font.width(share), ly, T.accent);
            ly += LINE;
        }
    }

    private int phaseAt(double mx, double my) {
        int i = (int) Math.floor((my - top - 21) / PHASE);
        return mx >= left + 10 && mx < left + 10 + sideW && i >= 0 && i <= data.phases().size() ? i : -1;
    }

    /** Название строки проекта: у тега — своё. */
    static Component name(String item) {
        return name(item, icon(item));
    }

    private static Component name(String item, ItemStack icon) {
        String key = "vivacore.project.item." + item.replace("#", "").replace(':', '.').replace('/', '.');
        return Language.getInstance().has(key) ? Component.translatable(key) : icon.getHoverName();
    }

    private static List<ItemStack> stacks(String item) {
        ResourceLocation id = ResourceLocation.tryParse(item.replace("#", ""));
        if (id == null) return List.of();
        if (!item.startsWith("#")) return List.of(new ItemStack(BuiltInRegistries.ITEM.get(id)));
        List<ItemStack> items = new ArrayList<>();
        BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, id)).forEach(i -> items.add(new ItemStack(i)));
        return items;
    }

    private static ItemStack icon(String item) {
        List<ItemStack> items = stacks(item);
        return items.isEmpty() ? ItemStack.EMPTY : items.get((int) (System.currentTimeMillis() / 1500 % items.size()));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int i = phaseAt(mx, my);
        if (i >= 0) {
            chosen = i;
            scroll = 0;
            rebuildWidgets();
            return true;
        }
        ProjectNetwork.Row r = button == 0 ? rowAt(mx, my) : null;
        if (r != null && KnowledgeClient.canShowRecipes() && !how.getOrDefault(r.item(), List.of()).isEmpty()) {
            List<ItemStack> open = visible(r.item());
            if (!open.isEmpty()) {
                KnowledgeClient.showRecipes(open);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll -= dy * 13;
        place();
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private final class TechButton extends Button {
        TechButton(int x, int y, int w, int h, Component text, boolean on, String what) {
            super(x, y, w, h, text, b -> PacketDistributor.sendToServer(new ProjectNetwork.Press(what)), DEFAULT_NARRATION);
            active = on;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            T.draw(g, !active ? "button_disabled" : isHoveredOrFocused() ? "button_hover" : "button", getX(), getY(), getWidth(), getHeight());
            renderString(g, font, !active ? T.dim : isHoveredOrFocused() ? T.title : T.text);
        }
    }
}
