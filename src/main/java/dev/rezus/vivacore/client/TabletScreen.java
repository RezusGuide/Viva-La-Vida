package dev.rezus.vivacore.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.rezus.vivacore.VivaClientConfig;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.journal.Journal;
import dev.rezus.vivacore.journal.JournalItems;
import dev.rezus.vivacore.knowledge.ClientKnowledge;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.Tablet;
import dev.rezus.vivacore.knowledge.net.TabletNetwork;
import dev.rezus.vivacore.stage.Stages;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Планшет знаний (задача 13; заметка «07 Книга знаний»). Что изучено, клиент знает от AStages, остальное — прогресс,
 * заметки, испытание — приходит с сервера вместе с экраном. Чужого и будущего экран не раскрывает: «???» и счётчики.
 * Знания — тремя разделами (часть Б): умения, встречи (до изучения — силуэт без подсказки), подвиги (название и счёт сразу).
 * Размер окна — от 304×228 до 460×290 единиц GUI: у Minecraft экран не меньше 320×240 при любом масштабе.
 */
public final class TabletScreen extends Screen {
    private static final int MIN_W = 304, MAX_W = 460, MIN_H = 228, MAX_H = 290;
    private static final int PAD = 18, LINE = 10, MEDAL = 24, SLOT = 18;

    private enum Tab { KNOWLEDGE, TRIAL, JOURNAL, ZHIVA }

    /** Строка списка: заголовок стадии (k = null) или знание. */
    private record Row(int stage, @Nullable Knowledge k, int height) {}

    /** Строка журнала: заголовок раздела (page = null) или открытая запись. */
    private record JournalRow(Journal.Section section, @Nullable TabletNetwork.Page page, int height) {}

    /** Ячейка состава на экране: подсказка и щелчок. */
    private record Spot(int x, int y, List<Component> tooltip, @Nullable ItemStack stack) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + SLOT && my >= y && my < y + SLOT;
        }
    }

    private final TabletNetwork.State data;
    private final Map<String, String> notes;
    private final Map<String, TabletNetwork.Progress> progress = new HashMap<>();
    private final List<String> story = new ArrayList<>();
    private final Set<Integer> folded = new HashSet<>();
    private final long openedAt = Util.getMillis();

    private Tab tab = Tab.KNOWLEDGE;
    private Knowledge.Kind kind = Knowledge.Kind.SKILL;
    @Nullable
    private Knowledge selected;
    private String query = "";
    private String noteDraft = "";
    private int storyPage;
    private double listScroll, bodyScroll;
    private int listHeight, bodyHeight;
    private int knownCount = -1;
    private int lastPhase;
    /** Планшет открыт сразу на знании — прокрутить к нему список. */
    private boolean reveal = true;
    /** Что тянут мышью: TRUE — полосу списка, FALSE — полосу описания. */
    @Nullable
    private Boolean dragging;

    private final List<Row> rows = new ArrayList<>();
    private final List<JournalRow> pages = new ArrayList<>();
    private final Set<Journal.Section> foldedPages = new HashSet<>();
    @Nullable
    private TabletNetwork.Page opened;
    private final List<Spot> spots = new ArrayList<>();
    @Nullable
    private EditBox search, note;
    private int left, top, w, h, listW, bodyX, bodyW, areaY, areaH, tabsRight;

    public TabletScreen(TabletNetwork.State data) {
        super(Component.translatable("vivacore.tablet.title"));
        this.data = data;
        this.notes = new HashMap<>(data.notes());
        for (TabletNetwork.Progress p : data.progress()) progress.put(p.id(), p);
        for (int i = 1; I18n.exists("vivacore.zhiva.story.page." + i); i++) story.add("vivacore.zhiva.story.page." + i);
        switch (data.page()) {
            case Tablet.PAGE_TRIAL -> tab = Tab.TRIAL;
            case Tablet.PAGE_ZHIVA -> tab = data.revealed() ? Tab.ZHIVA : Tab.KNOWLEDGE;
            default -> {
                if (data.page().startsWith(Tablet.PAGE_JOURNAL)) {
                    tab = Tab.JOURNAL;
                    String id = data.page().substring(Math.min(data.page().length(), Tablet.PAGE_JOURNAL.length() + 1));
                    for (TabletNetwork.Page p : data.journal()) if (!p.id().isEmpty() && p.id().equals(id)) opened = p;
                } else {
                    select(ClientKnowledge.index().get(data.page()));
                }
            }
        }
    }

    // --- данные ---

    private static boolean knows(Knowledge k) {
        return ClientKnowledge.knows(k);
    }

    private int stage() {
        return Math.max(data.stage(), ClientKnowledge.serverStage());
    }

    private static int known(Collection<Knowledge> list) {
        int n = 0;
        for (Knowledge k : list) if (knows(k)) n++;
        return n;
    }

    /** Будущее знание не выбирается: о нём известно только, что оно есть. */
    private void select(@Nullable Knowledge k) {
        if (k != null && !knows(k) && k.stage() > stage()) k = null;
        saveNote();
        selected = k;
        if (k != null) kind = k.kind();
        bodyScroll = 0;
        noteDraft = k == null ? "" : notes.getOrDefault(k.id(), "");
    }

    private void saveNote() {
        if (selected == null || !knows(selected)) return;
        String text = noteDraft.strip();
        if (text.equals(notes.getOrDefault(selected.id(), ""))) return;
        if (text.isEmpty()) notes.remove(selected.id());
        else notes.put(selected.id(), text);
        PacketDistributor.sendToServer(new TabletNetwork.SetNote(selected.id(), text));
    }

    /** Знания стадии в открытом разделе. */
    private List<Knowledge> ofStage(int s) {
        return ClientKnowledge.index().ofStage(s).stream().filter(k -> k.kind() == kind).toList();
    }

    private static List<Knowledge> ofKind(Knowledge.Kind kind) {
        return ClientKnowledge.index().shown().stream().filter(k -> k.kind() == kind).toList();
    }

    /** Название видно: изучено или это подвиг открытой стадии. */
    private boolean named(Knowledge k) {
        return knows(k) || k.kind() == Knowledge.Kind.FEAT && k.stage() <= stage();
    }

    /** «Умения 29 из 46 · стержни 20 из 20» — под заголовком текущей стадии; пусто — не та стадия или раздел. */
    private List<FormattedCharSequence> trialLines(int s) {
        if (kind != Knowledge.Kind.SKILL || s != data.stage() || data.required() <= 0) return List.of();
        int found = Math.max(0, ClientKnowledge.index().skillsOf(s).size() - data.missing().size());
        if (data.homes() >= 0) {
            return font.split(Component.translatable("vivacore.tablet.trial.line_homes", found, data.required(), data.homes(), data.homesNeed()), listW - 21);
        }
        return font.split(data.rods() < 0 ? Component.translatable("vivacore.tablet.trial.line", found, data.required())
                : Component.translatable("vivacore.tablet.trial.line_rods", found, data.required(), data.rods(), data.rodsNeed()), listW - 21);
    }

    private void buildPages() {
        pages.clear();
        for (Journal.Section s : Journal.Section.values()) {
            List<TabletNetwork.Page> all = data.journal().stream().filter(p -> p.section() == s.ordinal()).toList();
            if (all.isEmpty()) continue;
            pages.add(new JournalRow(s, null, 24));
            if (foldedPages.contains(s)) continue;
            for (TabletNetwork.Page p : all) if (!p.id().isEmpty()) pages.add(new JournalRow(s, p, MEDAL + 1));
        }
        listHeight = pages.stream().mapToInt(JournalRow::height).sum();
    }

    private void buildRows() {
        if (tab == Tab.JOURNAL) {
            buildPages();
            return;
        }
        rows.clear();
        String q = query.strip().toLowerCase(Locale.ROOT);
        for (int s = 1; s <= Stages.NAMES.size(); s++) {
            List<Knowledge> all = ofStage(s);
            if (all.isEmpty()) continue;
            if (!q.isEmpty()) {
                // неизученное поиском не найти: иначе название можно подобрать
                for (Knowledge k : all) if (named(k) && matches(k, q)) rows.add(new Row(s, k, MEDAL + 1));
                continue;
            }
            int trial = trialLines(s).size();
            rows.add(new Row(s, null, 24 + (trial == 0 ? 0 : trial * LINE + 3)));
            if (folded.contains(s)) continue;
            for (Knowledge k : all) if (knows(k)) rows.add(new Row(s, k, MEDAL + 1));
            if (s <= stage()) for (Knowledge k : all) if (!knows(k)) rows.add(new Row(s, k, MEDAL + 1));
        }
        listHeight = rows.stream().mapToInt(Row::height).sum();
    }

    private boolean matches(Knowledge k, String q) {
        return k.title().getString().toLowerCase(Locale.ROOT).contains(q)
                || notes.getOrDefault(k.id(), "").toLowerCase(Locale.ROOT).contains(q);
    }

    private static List<ItemStack> stacks(Knowledge k) {
        List<ItemStack> out = new ArrayList<>();
        k.items().forEach(i -> out.add(new ItemStack(i)));
        if (out.isEmpty()) for (Block b : k.blocks()) if (b.asItem() != Items.AIR) out.add(new ItemStack(b));
        return out;
    }

    private static ItemStack egg(EntityType<?> type) {
        var egg = SpawnEggItem.byId(type);
        return new ItemStack(egg == null ? VivaRegistries.KNOWLEDGE_PAGE.get() : egg);
    }

    private static ItemStack icon(Knowledge k) {
        if (k.icon() != null) return new ItemStack(k.icon());
        List<ItemStack> s = stacks(k);
        if (!s.isEmpty()) return s.getFirst();
        return k.entities().isEmpty() ? new ItemStack(VivaRegistries.KNOWLEDGE_PAGE.get()) : egg(k.entities().iterator().next());
    }

    // --- вид ---

    /** «Маска спадает»: 0 — цела, 1–3 — трещины, 4–6 — осколки, 7 — конец. */
    private int maskPhase() {
        if (!data.unmask()) return 7;
        long t = Util.getMillis() - openedAt - 900;
        if (t < 0) return 0;
        return t < 1500 ? 1 + (int) (t / 500) : Math.min(7, 4 + (int) ((t - 1500) / 260));
    }

    private TabletTheme theme() {
        return data.revealed() && maskPhase() >= 4 ? TabletTheme.TECH : TabletTheme.WARM;
    }

    private boolean recipesShown() {
        return selected != null && knows(selected) && KnowledgeClient.canShowRecipes() && !stacks(selected).isEmpty();
    }

    @Override
    protected void init() {
        w = Mth.clamp(width - 16, MIN_W, MAX_W);
        h = Mth.clamp(height - 12, MIN_H, MAX_H);
        left = (width - w) / 2;
        top = (height - h) / 2 + 2;
        areaY = top + 42 + (tab == Tab.KNOWLEDGE ? 20 : 0); // над знаниями — разделы
        areaH = top + h - 17 - areaY;
        listW = Mth.clamp((w - 2 * PAD) * 2 / 5, 116, 168);
        bodyX = left + PAD + listW + 4;
        bodyW = left + w - PAD - bodyX;
        search = null;
        note = null;
        buildRows();
        if (reveal) showSelected();
        reveal = false;
        clampScroll();

        int x = left + PAD;
        for (Tab t : Tab.values()) {
            if (t == Tab.ZHIVA && !data.revealed()) continue;
            Component name = Component.translatable("vivacore.tablet.tab." + t.name().toLowerCase(Locale.ROOT));
            int tw = font.width(name) + 14;
            addRenderableWidget(new TabletButton(x, top + 21, tw, 18, name, "tab", () -> tab == t, () -> {
                saveNote();
                tab = t;
                bodyScroll = 0;
                listScroll = 0;
                rebuildWidgets();
            }));
            x += tw + 2;
        }
        tabsRight = x;

        int bottom = areaY + areaH;
        if (tab == Tab.KNOWLEDGE) {
            int full = w - 2 * PAD, bw = (full - 4) / 3;
            for (Knowledge.Kind each : Knowledge.Kind.values()) {
                List<Knowledge> all = ofKind(each);
                int i = each.ordinal();
                Component name = Component.translatable("vivacore.tablet.kind." + each.id(), known(all), all.size());
                addRenderableWidget(new TabletButton(left + PAD + i * (bw + 2), top + 41, i == 2 ? full - 2 * (bw + 2) : bw, 18, name, "tab", () -> kind == each, () -> {
                    saveNote();
                    if (selected != null && selected.kind() != each) selected = null;
                    kind = each;
                    listScroll = 0;
                    bodyScroll = 0;
                    rebuildWidgets();
                }));
            }
            search = field(left + PAD + 18, areaY + 5, listW - 24, "vivacore.tablet.search", 40, query);
            search.setResponder(s -> {
                if (s.equals(query)) return;
                query = s;
                listScroll = 0;
                buildRows();
            });
            if (selected != null && knows(selected)) {
                note = field(bodyX + 21, bottom - 17, bodyW - 30, "vivacore.tablet.note", VivaConfig.knowledgeNoteLength(), noteDraft);
                note.setResponder(s -> noteDraft = s);
                if (recipesShown()) {
                    List<ItemStack> items = stacks(selected);
                    addRenderableWidget(new TabletButton(bodyX + 4, bottom - 42, bodyW - 8, 18,
                            Component.translatable("vivacore.tablet.recipes"), "button", () -> false, () -> KnowledgeClient.showRecipes(items)));
                }
            }
        } else if (tab == Tab.ZHIVA) {
            addRenderableWidget(new TabletButton(left + PAD + 5, bottom - 23, 30, 18, Component.literal("<"), "button",
                    () -> false, () -> turn(-1))).active = storyPage > 0;
            addRenderableWidget(new TabletButton(left + w - PAD - 35, bottom - 23, 30, 18, Component.literal(">"), "button",
                    () -> false, () -> turn(1))).active = storyPage < story.size() - 1;
        }
    }

    private void turn(int by) {
        storyPage = Mth.clamp(storyPage + by, 0, Math.max(0, story.size() - 1));
        bodyScroll = 0;
        rebuildWidgets();
    }

    private EditBox field(int x, int y, int width, String hintKey, int max, String value) {
        Component hint = Component.translatable(hintKey);
        EditBox box = new EditBox(font, x, y, width, 10, hint);
        box.setBordered(false);
        box.setMaxLength(max);
        box.setValue(value);
        box.setHint(hint.copy().withColor(theme().dim & 0xFFFFFF));
        box.setTextColor(theme().text);
        return addRenderableWidget(box);
    }

    @Override
    public void tick() {
        int now = known(ClientKnowledge.index().shown());
        if (now != knownCount) { // узнал что-то с открытым планшетом
            boolean first = knownCount < 0;
            knownCount = now;
            if (!first) rebuildWidgets();
        }
        int phase = maskPhase();
        if (data.unmask() && phase != lastPhase) {
            if (phase <= 4) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(
                        phase == 4 ? SoundEvents.GLASS_BREAK : SoundEvents.AMETHYST_BLOCK_HIT, phase == 4 ? 0.7f : 0.5f + phase * 0.1f));
            }
            boolean flip = phase >= 4 && lastPhase < 4;
            lastPhase = phase;
            if (flip) rebuildWidgets();
        }
    }

    // --- рисование ---

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        TabletTheme t = theme();
        spots.clear();
        if (left >= 42) { // знамёна — только когда по бокам есть место
            String banner = "banner_" + VivaClientConfig.tabletEmblem();
            t.draw(g, banner, left - 38, top + 14, 33, 46);
            t.draw(g, banner, left + w + 5, top + 14, 33, 46);
        }
        t.draw(g, "frame", left, top, w, h);
        int phase = maskPhase();
        if (phase != 4 && phase != 5) title(g, t); // под осколками табличка торчала бы сверху
        Collection<Knowledge> all = ClientKnowledge.index().shown();
        Component count = Component.translatable("vivacore.tablet.count", known(all), all.size());
        int right = left + w - PAD - 2;
        if (right - font.width(count) < tabsRight + 2) { // тесно — только числа
            count = Component.translatable("vivacore.tablet.stage_count", known(all), all.size());
        }
        g.drawString(font, count, right - font.width(count), top + 26, t.dim);

        switch (tab) {
            case KNOWLEDGE -> {
                renderList(g, t, mx, my);
                renderDetails(g, t);
            }
            case TRIAL -> renderTrial(g, t);
            case JOURNAL -> {
                renderPages(g, t, mx, my);
                renderPage(g, t);
            }
            case ZHIVA -> renderZhiva(g, t);
        }
    }

    private void title(GuiGraphics g, TabletTheme t) {
        Component name = Component.translatable(t == TabletTheme.TECH ? "vivacore.tablet.title.tech" : "vivacore.tablet.title");
        int pw = font.width(name) + 44;
        t.draw(g, "plaque", (width - pw) / 2, top - 3, pw, 21);
        t.draw(g, "gem", (width - pw) / 2 + 7, top + 3, 9, 9);
        t.draw(g, "gem", (width + pw) / 2 - 16, top + 3, 9, 9);
        g.drawCenteredString(font, name, width / 2, top + 4, t.title);
    }

    /** Над списком знаний — поиск, журналу он не нужен. */
    private int listY() {
        return tab == Tab.JOURNAL ? areaY : areaY + 20;
    }

    private int listH() {
        return tab == Tab.JOURNAL ? areaH : areaH - 20;
    }

    private static ItemStack icon(Journal.Section s) {
        return new ItemStack(switch (s) {
            case ORION -> JournalItems.MEMORY_MODULE.get();
            case CREW -> JournalItems.CREW_DIARY.get();
            case INFECTED -> JournalItems.INFECTED_DIARY.get();
            case ZHIVA -> VivaRegistries.MEMORY_CRYSTAL.get();
            case VILLAGE -> Items.COD;
        });
    }

    private static Component pageTitle(TabletNetwork.Page p) {
        return Component.translatable("vivacore.journal.entry." + p.id());
    }

    /** Журнал: слева — разделы и открытые записи. */
    private void renderPages(GuiGraphics g, TabletTheme t, int mx, int my) {
        int x = left + PAD, inner = listW - 15;
        t.draw(g, "panel", x, listY(), listW, listH());
        g.enableScissor(x + 3, listY() + 3, x + listW - 3, listY() + listH() - 3);
        int y = listY() + 4 - (int) listScroll;
        for (JournalRow r : pages) {
            if (y + r.height > listY() && y < listY() + listH()) {
                boolean hover = inList(mx, my) && my >= y && my < y + r.height;
                if (r.page == null) {
                    int total = 0, have = 0;
                    for (TabletNetwork.Page p : data.journal()) {
                        if (p.section() != r.section.ordinal()) continue;
                        total++;
                        if (!p.id().isEmpty()) have++;
                    }
                    t.draw(g, hover ? "tab_hover" : "tab", x + 4, y, inner, 23);
                    g.renderFakeItem(icon(r.section), x + 7, y + 3);
                    line(g, Component.translatable("vivacore.journal.section." + r.section.id()), x + 28, y + 3, inner - 28, t.title);
                    line(g, Component.translatable("vivacore.tablet.stage_count", have, total), x + 28, y + 12, inner - 28, t.dim);
                } else {
                    boolean chosen = r.page == opened;
                    t.draw(g, "stage_" + r.page.stage(), x + 8, y + 4, 16, 16);
                    if (chosen) t.draw(g, "medal_selected", x + 4, y, MEDAL, MEDAL);
                    List<FormattedCharSequence> lines = font.split(pageTitle(r.page), inner - MEDAL - 4);
                    int ty = y + (lines.size() > 1 ? 3 : 8);
                    for (int i = 0; i < Math.min(2, lines.size()); i++) {
                        g.drawString(font, lines.get(i), x + MEDAL + 8, ty + i * LINE, chosen ? t.title : hover ? t.accent : t.text);
                    }
                }
            }
            y += r.height;
        }
        g.disableScissor();
        scrollbar(g, t, x + listW - 10, listY() + 4, listH() - 8, listScroll, listHeight, listH() - 8);
    }

    /** Журнал: справа — текст записи. */
    private void renderPage(GuiGraphics g, TabletTheme t) {
        t.draw(g, "panel", bodyX, areaY, bodyW, areaH);
        if (opened == null) {
            int y = scene(g, t);
            boolean any = data.journal().stream().anyMatch(p -> !p.id().isEmpty());
            for (FormattedCharSequence l : font.split(Component.translatable(any ? "vivacore.journal.pick" : "vivacore.journal.empty"), bodyW - 16)) {
                g.drawString(font, l, bodyX + (bodyW - font.width(l)) / 2, y, t.dim);
                y += LINE;
            }
            village(g, t, y + 6);
            return;
        }
        int x = bodyX + 7, width = bodyW - 18, viewTop = areaY + 4, bottom = areaY + areaH - 4, viewH = bottom - viewTop;
        bodyScroll = Mth.clamp(bodyScroll, 0, Math.max(0, bodyHeight - viewH));
        g.enableScissor(bodyX + 3, viewTop, bodyX + bodyW - 3, bottom);
        int y = viewTop + 3 - (int) bodyScroll, start = y;
        t.draw(g, "medal_known", x, y, MEDAL, MEDAL);
        Journal.Section section = Journal.Section.values()[opened.section()];
        g.renderFakeItem(icon(section), x + 4, y + 4);
        int ty = text(g, pageTitle(opened), x + MEDAL + 5, y + 3, width - MEDAL - 5, t.title);
        g.drawString(font, Component.translatable("vivacore.journal.section." + section.id()), x + MEDAL + 5, ty, t.dim);
        y = Math.max(y + MEDAL, ty + LINE) + 3;
        t.draw(g, "line", x, y + 3, width, 3);
        t.draw(g, "gem", x + width / 2 - 4, y, 9, 9);
        y = text(g, Component.translatable("vivacore.journal.entry." + opened.id() + ".text"), x, y + 13, width, t.text);
        g.disableScissor();
        bodyHeight = y - start + 4;
        scrollbar(g, t, bodyX + bodyW - 10, viewTop + 1, viewH - 2, bodyScroll, bodyHeight, viewH);
    }

    private void renderList(GuiGraphics g, TabletTheme t, int mx, int my) {
        int x = left + PAD;
        t.draw(g, search != null && search.isFocused() ? "field_focused" : "field", x, areaY, listW, 18);
        t.draw(g, "lens", x + 5, areaY + 5, 9, 9);
        t.draw(g, "panel", x, listY(), listW, listH());
        if (rows.isEmpty()) {
            text(g, Component.translatable("vivacore.tablet.search.none"), x + 6, listY() + 6, listW - 12, t.dim);
            return;
        }
        int inner = listW - 15;
        g.enableScissor(x + 3, listY() + 3, x + listW - 3, listY() + listH() - 3);
        int y = listY() + 4 - (int) listScroll;
        for (Row r : rows) {
            if (y + r.height > listY() && y < listY() + listH()) {
                boolean hover = inList(mx, my) && my >= y && my < y + r.height;
                if (r.k == null) renderStage(g, t, r.stage, x + 4, y, inner, hover);
                else renderRow(g, t, r.k, x + 4, y, inner, hover);
            }
            y += r.height;
        }
        g.disableScissor();
        scrollbar(g, t, x + listW - 10, listY() + 4, listH() - 8, listScroll, listHeight, listH() - 8);
    }

    private void renderStage(GuiGraphics g, TabletTheme t, int stage, int x, int y, int width, boolean hover) {
        List<Knowledge> all = ofStage(stage);
        boolean future = stage > stage();
        t.draw(g, hover ? "tab_hover" : "tab", x, y, width, 23);
        if (future) t.draw(g, "lock", x + 7, y + 6, 8, 10);
        else t.draw(g, "stage_" + stage, x + 3, y + 3, 16, 16);
        // имя будущей стадии не выдаём заранее (Батыр, 23.12)
        line(g, future ? Knowledge.HIDDEN : Stages.title(stage), x + 22, y + 3, width - 24, future ? t.dim : t.title);
        line(g, future ? Component.translatable("vivacore.tablet.future", all.size())
                : Component.translatable("vivacore.tablet.stage_count", known(all), all.size()), x + 22, y + 12, width - 24, t.dim);
        int ty = y + 25;
        for (FormattedCharSequence l : trialLines(stage)) {
            g.drawString(font, l, x + 3, ty, t.accent);
            ty += LINE;
        }
    }

    private void renderRow(GuiGraphics g, TabletTheme t, Knowledge k, int x, int y, int width, boolean hover) {
        boolean known = knows(k);
        medal(g, t, k, x, y);
        if (k == selected) t.draw(g, "medal_selected", x, y, MEDAL, MEDAL);
        int color = k == selected ? t.title : hover ? t.accent : known ? t.text : t.dim;
        TabletNetwork.Progress p = known || k.kind() != Knowledge.Kind.FEAT ? null : progress.get(k.id());
        if (!known && k.kind() == Knowledge.Kind.FEAT) { // подвиг в пути: название и счёт
            line(g, k.title(), x + MEDAL + 4, y + (p == null ? 8 : 3), width - MEDAL - 4, color);
            if (p != null) line(g, Component.translatable("vivacore.tablet.stage_count", p.found(), p.total()), x + MEDAL + 4, y + 3 + LINE, width - MEDAL - 4, t.accent);
            return;
        }
        if (!known) {
            line(g, k.kind() == Knowledge.Kind.ENCOUNTER ? Component.translatable("vivacore.tablet.near") : Knowledge.HIDDEN, x + MEDAL + 4, y + 8, width - MEDAL - 4, color);
            return;
        }
        List<FormattedCharSequence> lines = font.split(k.title(), width - MEDAL - 4);
        int ty = y + (lines.size() > 1 ? 3 : 8);
        for (int i = 0; i < Math.min(2, lines.size()); i++) g.drawString(font, lines.get(i), x + MEDAL + 4, ty + i * LINE, color);
        if (notes.containsKey(k.id())) { // перо поверх иконки: есть заметка
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            t.draw(g, "feather", x + MEDAL - 9, y + MEDAL - 11, 11, 11);
            g.pose().popPose();
        }
    }

    private void medal(GuiGraphics g, TabletTheme t, Knowledge k, int x, int y) {
        boolean known = knows(k);
        t.draw(g, known ? "medal_known" : "medal_open", x, y, MEDAL, MEDAL);
        if (known || k.kind() == Knowledge.Kind.FEAT) g.renderFakeItem(icon(k), x + 4, y + 4);
        else if (k.kind() == Knowledge.Kind.ENCOUNTER) silhouette(g, t, icon(k), x + 4, y + 4);
        else t.draw(g, "question", x + 8, y + 7, 8, 10);
    }

    /** Предмет одним тёмным пятном. */
    private static void silhouette(GuiGraphics g, TabletTheme t, ItemStack stack, int x, int y) {
        int light = 0x90000000 | t.dim & 0xFFFFFF; // светлое пятно позади: тёмное на тёмном не видно
        g.fill(x + 1, y - 1, x + 15, y + 17, light);
        g.fill(x - 1, y + 1, x + 1, y + 15, light);
        g.fill(x + 15, y + 1, x + 17, y + 15, light);
        g.setColor(0, 0, 0, 1); // сам дорисует то, что было раньше
        g.renderFakeItem(stack, x, y);
        g.setColor(1, 1, 1, 1);
    }

    private void renderDetails(GuiGraphics g, TabletTheme t) {
        t.draw(g, "panel", bodyX, areaY, bodyW, areaH);
        if (selected == null) {
            int y = scene(g, t);
            Component hint = Component.translatable(t == TabletTheme.TECH ? "vivacore.tablet.empty.tech" : "vivacore.tablet.empty");
            for (FormattedCharSequence l : font.split(hint, bodyW - 16)) {
                g.drawString(font, l, bodyX + (bodyW - font.width(l)) / 2, y, t.dim);
                y += LINE;
            }
            village(g, t, y + 6);
            return;
        }
        boolean known = knows(selected);
        int bottom = areaY + areaH - 4;
        if (known) {
            t.draw(g, note != null && note.isFocused() ? "field_focused" : "field", bodyX + 4, bottom - 18, bodyW - 8, 18);
            t.draw(g, "feather", bodyX + 8, bottom - 15, 11, 11);
            bottom -= recipesShown() ? 40 : 20;
        }
        int x = bodyX + 7, width = bodyW - 18, viewTop = areaY + 4, viewH = bottom - viewTop;
        bodyScroll = Mth.clamp(bodyScroll, 0, Math.max(0, bodyHeight - viewH));
        g.enableScissor(bodyX + 3, viewTop, bodyX + bodyW - 3, bottom);
        int y = viewTop + 3 - (int) bodyScroll, start = y;
        medal(g, t, selected, x, y);
        int ty = y;
        boolean feat = selected.kind() == Knowledge.Kind.FEAT, met = selected.kind() == Knowledge.Kind.ENCOUNTER;
        for (FormattedCharSequence l : font.split(named(selected) ? selected.title() : met ? Component.translatable("vivacore.tablet.near") : Knowledge.HIDDEN, width - MEDAL - 5)) {
            g.drawString(font, l, x + MEDAL + 5, ty + 3, t.title);
            ty += LINE;
        }
        g.drawString(font, selected.stageTitle(), x + MEDAL + 5, ty + 3, t.dim);
        y = Math.max(y + MEDAL, ty + 3 + LINE) + 3;
        t.draw(g, "line", x, y + 3, width, 3);
        t.draw(g, "gem", x + width / 2 - 4, y, 9, 9);
        y += 13;
        if (known) {
            if (!selected.text().isEmpty()) y = text(g, selected.description(), x, y, width, t.text) + 5;
            y = renderContents(g, t, x, y, width, viewTop, bottom);
        } else {
            boolean waits = data.waiting().contains(selected.id());
            if (waits) y = text(g, Component.translatable("vivacore.knowledge.waiting"), x, y, width, t.accent) + 5;
            else if (!feat) y = text(g, Component.translatable(met ? "vivacore.tablet.near.about" : "vivacore.tablet.open.about"), x, y, width, t.dim) + 5;
            if (!met && !selected.hint().isEmpty()) y = text(g, selected.hintText(), x, y, width, t.text) + 6;
            TabletNetwork.Progress p = progress.get(selected.id());
            if (p != null) {
                g.drawString(font, Component.translatable(feat ? "vivacore.knowledge.feat.progress" : "vivacore.knowledge.progress", p.found(), p.total()), x, y, t.accent);
                bar(g, t, x, y + 11, width, p.found(), p.total());
                y += 20;
            }
        }
        g.disableScissor();
        bodyHeight = y - start + 4;
        scrollbar(g, t, bodyX + bodyW - 10, viewTop + 1, viewH - 2, bodyScroll, bodyHeight, viewH);
    }

    /** Предметы и мобы знания. Щелчок по предмету — его рецепты. */
    private int renderContents(GuiGraphics g, TabletTheme t, int x, int y, int width, int viewTop, int viewBottom) {
        List<ItemStack> icons = stacks(selected);
        int items = icons.size();
        List<EntityType<?>> entities = List.copyOf(selected.entities());
        for (EntityType<?> e : entities) icons.add(egg(e));
        if (icons.isEmpty()) return y;
        g.drawString(font, Component.translatable("vivacore.tablet.items"), x, y, t.title);
        y += 11;
        int perRow = Math.max(1, width / SLOT);
        for (int i = 0; i < icons.size(); i++) {
            int sx = x + i % perRow * SLOT, sy = y + i / perRow * SLOT;
            if (sy + SLOT <= viewTop || sy >= viewBottom) continue;
            ItemStack stack = icons.get(i);
            t.draw(g, "slot", sx, sy, SLOT, SLOT);
            g.renderFakeItem(stack, sx + 1, sy + 1);
            spots.add(i < items ? new Spot(sx, sy, getTooltipFromItem(minecraft, stack), stack)
                    : new Spot(sx, sy, List.of(entities.get(i - items).getDescription()), null));
        }
        return y + (icons.size() + perRow - 1) / perRow * SLOT;
    }

    private void renderTrial(GuiGraphics g, TabletTheme t) {
        int x = left + PAD, width = w - 2 * PAD;
        t.draw(g, "panel", x, areaY, width, areaH);
        int stage = data.stage(), total = ClientKnowledge.index().skillsOf(stage).size(), found = Math.max(0, total - data.missing().size());
        t.draw(g, "stage_" + stage, x + 8, areaY + 6, 16, 16);
        line(g, Component.translatable("vivacore.tablet.trial.title", Stages.title(stage)), x + 29, areaY + 5, width - 38, t.title);
        line(g, Component.translatable("vivacore.tablet.trial.count", found, total, data.required()), x + 29, areaY + 15, width - 38, t.dim);
        bar(g, t, x + 8, areaY + 27, width - 16, found, Math.max(1, data.required()));
        int viewTop = areaY + 38, bottom = areaY + areaH - 4, inner = width - 24;
        bodyScroll = Mth.clamp(bodyScroll, 0, Math.max(0, bodyHeight - (bottom - viewTop)));
        g.enableScissor(x + 3, viewTop, x + width - 3, bottom);
        int y = viewTop - (int) bodyScroll, start = y;
        String key = total == 0 ? "none" : found >= data.required() ? "ready" : "missing";
        if (data.rods() >= 0) { // стадия 3: стержни ифрита (21.12)
            y = text(g, Component.translatable("vivacore.tablet.trial.rods", data.rods(), data.rodsNeed()), x + 8, y, inner, t.accent) + 3;
            y = text(g, Component.translatable(data.rods() >= data.rodsNeed() ? "vivacore.tablet.trial.rods_done" : "vivacore.tablet.trial.rods_hint",
                    Math.max(0, data.required() - found)), x + 8, y, inner, t.dim) + 5;
        }
        if (data.homes() >= 0) { // стадия 2: дома с печатью строителя (22.12)
            y = text(g, Component.translatable("vivacore.tablet.trial.homes", data.homes(), data.homesNeed()), x + 8, y, inner, t.accent) + 3;
            if (!data.homesWait().isEmpty()) {
                y = text(g, Component.translatable("vivacore.tablet.trial.homes_wait", String.join(", ", data.homesWait())), x + 8, y, inner, t.text) + 3;
            }
            y = text(g, Component.translatable(data.homes() >= data.homesNeed() ? "vivacore.tablet.trial.homes_done" : "vivacore.tablet.trial.homes_hint",
                    Math.max(0, data.required() - found)), x + 8, y, inner, t.dim) + 5;
        }
        var project = data.project();
        if (!project.id().isEmpty()) { // стадия 4: «Пусковой комплекс», только текущая фаза
            boolean ready = project.id().equals(dev.rezus.vivacore.project.ProjectNetwork.START);
            y = text(g, ready ? Component.translatable("vivacore.project.ready") : Component.translatable("vivacore.tablet.trial.project",
                    Component.translatable("vivacore.project.phase." + project.id())), x + 8, y, inner, t.accent) + 3;
            for (var r : project.rows()) {
                y = text(g, Component.translatable("vivacore.tablet.trial.project_row", ProjectScreen.name(r.item()), r.need() - r.have()), x + 14, y, inner - 6, t.text) + 1;
            }
            y = ready ? y + 2 : text(g, Component.translatable("vivacore.tablet.trial.project_hint"), x + 8, y + 2, inner, t.dim) + 5;
        }
        y = text(g, Component.translatable("vivacore.tablet.trial." + key, data.required()), x + 8, y, inner, t.text) + 5;
        for (String id : data.missing()) {
            Knowledge k = ClientKnowledge.index().get(id);
            if (k == null) continue;
            boolean noHint = k.hint().isEmpty();
            t.draw(g, "medal_open", x + 8, y, MEDAL, MEDAL);
            t.draw(g, "question", x + 16, y + 7, 8, 10);
            g.drawString(font, Knowledge.HIDDEN, x + 38, y + (noHint ? 8 : 2), t.title);
            int end = noHint ? y : text(g, k.hintText(), x + 38, y + 12, inner - 30, t.dim);
            y = Math.max(y + MEDAL, end) + 4;
        }
        g.disableScissor();
        bodyHeight = y - start;
        scrollbar(g, t, x + width - 10, viewTop, bottom - viewTop, bodyScroll, bodyHeight, bottom - viewTop);
    }

    private void renderZhiva(GuiGraphics g, TabletTheme t) {
        int x = left + PAD, wide = w - 2 * PAD;
        t.draw(g, "panel", x, areaY, wide, areaH);
        t.draw(g, "emblem_" + VivaClientConfig.tabletEmblem(), x + 8, areaY + 6, 21, 21);
        g.drawString(font, Component.translatable("vivacore.zhiva.terminal.story"), x + 36, areaY + 7, t.title);
        line(g, bondLine(), x + 36, areaY + 19, wide - 44, t.dim);
        t.draw(g, "line", x + 8, areaY + 31, wide - 16, 3);
        if (story.isEmpty()) return;
        int viewTop = areaY + 38, bottom = areaY + areaH - 26;
        bodyScroll = Mth.clamp(bodyScroll, 0, Math.max(0, bodyHeight - (bottom - viewTop)));
        g.enableScissor(x + 3, viewTop, x + wide - 3, bottom);
        int y = viewTop - (int) bodyScroll;
        bodyHeight = text(g, Component.translatable(story.get(storyPage)), x + 10, y, wide - 28, t.text) - y;
        g.disableScissor();
        scrollbar(g, t, x + wide - 10, viewTop, bottom - viewTop, bodyScroll, bodyHeight, bottom - viewTop);
        g.drawCenteredString(font, Component.translatable("vivacore.tablet.page", storyPage + 1, story.size()), width / 2, areaY + areaH - 18, t.dim);
    }

    /** Близость с Живой (задача 19, п. 11): attachment синхронизирован, пороги — из серверного конфига (он тоже у клиента). */
    private Component bondLine() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return Component.empty();
        if (mc.player.getData(dev.rezus.vivacore.VivaRegistries.ZHIVA).state() == dev.rezus.vivacore.zhiva.ZhivaState.REMOVED) {
            return Component.translatable("vivacore.zhiva.bond.silent");
        }
        int points = mc.player.getData(dev.rezus.vivacore.VivaRegistries.ZHIVA_BOND).points();
        int level = dev.rezus.vivacore.zhiva.ZhivaCloseness.level(points), next = dev.rezus.vivacore.zhiva.ZhivaCloseness.nextThreshold(points);
        return next < 0 ? Component.translatable("vivacore.zhiva.bond.line_max", level, points)
                : Component.translatable("vivacore.zhiva.bond.line", level, points, next);
    }

    /** Текст с переносом; вернёт y под последней строкой. */
    private int text(GuiGraphics g, Component c, int x, int y, int width, int color) {
        for (FormattedCharSequence l : font.split(c, width)) {
            g.drawString(font, l, x, y, color);
            y += LINE;
        }
        return y;
    }

    /** Картинка пустой страницы. С метками мест на низком экране ей нет места: важнее метки. @return где начинать текст */
    private int scene(GuiGraphics g, TabletTheme t) {
        int marks = data.lab().isPresent() || data.hold().isPresent() ? 5 * LINE : 0;
        if (marks > 0 && areaH < 64 + 40 + 5 * LINE + marks) return areaY + 6;
        int y = areaY + Math.max(8, (areaH - 64 - 40 - marks) / 2);
        t.draw(g, "scene", bodyX + (bodyW - 72) / 2, y, 72, 64);
        return y + 70;
    }

    /** Метки «Деревня» (задача 24), «Лаборатория» и «Третий трюм» (23.12): где они и в какой стороне от игрока. */
    private void village(GuiGraphics g, TabletTheme t, int y) {
        if (data.village().isPresent()) {
            y = mark(g, "vivacore.tablet.village", data.village().get(), y, t.accent);
            Component rep = ReputationHud.line(); // уровень репутации в деревне (21.12)
            if (rep != null) y = centered(g, rep, y, t.text);
        }
        if (data.lab().isPresent()) y = mark(g, "vivacore.tablet.lab", data.lab().get(), y + 2, t.accent);
        if (data.hold().isPresent()) mark(g, "vivacore.tablet.hold", data.hold().get(), y + 2, t.accent);
    }

    private int mark(GuiGraphics g, String key, net.minecraft.core.BlockPos to, int y, int color) {
        var p = minecraft.player;
        if (p.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            return centered(g, Component.translatable(key + ".other", to.getX(), to.getZ()), y, color);
        }
        double dx = to.getX() + 0.5 - p.getX(), dz = to.getZ() + 0.5 - p.getZ();
        int side = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45), 8);
        return centered(g, dx * dx + dz * dz < 24 * 24 ? Component.translatable(key + ".here")
                : Component.translatable(key, (int) Math.hypot(dx, dz), Component.translatable("vivacore.tablet.side." + side), to.getX(), to.getZ()), y, color);
    }

    private int centered(GuiGraphics g, Component text, int y, int color) {
        for (FormattedCharSequence l : font.split(text, bodyW - 16)) {
            g.drawString(font, l, bodyX + (bodyW - font.width(l)) / 2, y, color);
            y += LINE;
        }
        return y;
    }

    /** Одна строка, длинная — с многоточием. */
    private void line(GuiGraphics g, Component c, int x, int y, int width, int color) {
        String s = c.getString();
        if (font.width(s) > width) s = font.plainSubstrByWidth(s, width - font.width("…")) + "…";
        g.drawString(font, s, x, y, color);
    }

    private static void bar(GuiGraphics g, TabletTheme t, int x, int y, int width, int value, int max) {
        t.draw(g, "bar", x, y, width, 7);
        int fill = Mth.clamp((width - 4) * value / max, 0, width - 4);
        if (fill > 1) t.draw(g, "bar_fill", x + 2, y + 2, fill, 3);
    }

    private static void scrollbar(GuiGraphics g, TabletTheme t, int x, int y, int height, double scroll, int content, int view) {
        if (content <= view) return;
        t.draw(g, "track", x, y, 6, height);
        int size = Math.max(14, height * view / content);
        t.draw(g, "thumb", x, y + (int) ((height - size) * scroll / (content - view)), 6, size);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        int phase = maskPhase();
        if (phase >= 1 && phase <= 6) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 400); // выше иконок предметов
            RenderSystem.enableBlend();
            g.blit(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "textures/gui/tablet/mask_" + phase + ".png"),
                    left, top, w, h, 0, 0, 256, 224, 256, 224);
            g.pose().popPose();
            return;
        }
        for (Spot s : spots) {
            if (s.contains(mx, my) && my < areaY + areaH - (recipesShown() ? 44 : 24)) {
                g.renderComponentTooltip(font, s.tooltip, mx, my);
                return;
            }
        }
        if (note != null && mx >= bodyX + 4 && mx < bodyX + 20 && my >= areaY + areaH - 22 && my < areaY + areaH - 4) {
            g.renderTooltip(font, Component.translatable("vivacore.tablet.note.tooltip"), mx, my);
        }
    }

    // --- ввод ---

    private boolean inList(double mx, double my) {
        return (tab == Tab.KNOWLEDGE || tab == Tab.JOURNAL) && mx >= left + PAD && mx < left + PAD + listW && my >= listY() + 3 && my < listY() + listH() - 3;
    }

    private void showSelected() {
        int y = 0;
        for (Row r : rows) {
            if (r.k != null && r.k == selected) listScroll = y - (listH() - r.height) / 2.0;
            y += r.height;
        }
    }

    private void clampScroll() {
        listScroll = Mth.clamp(listScroll, 0, Math.max(0, listHeight - (listH() - 8)));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        setFocused(null);
        if (button != 0) return false;
        if (inList(mx, my)) {
            if (listHeight > listH() - 8 && mx >= left + PAD + listW - 11) {
                dragging = true;
                return mouseDragged(mx, my, button, 0, 0);
            }
            return clickRow(my);
        }
        for (Spot s : spots) {
            if (s.stack != null && s.contains(mx, my)) {
                click();
                KnowledgeClient.showRecipes(List.of(s.stack));
                return true;
            }
        }
        if (mx >= left + w - PAD - 11 && mx < left + w - PAD && my >= areaY && my < areaY + areaH) {
            dragging = false;
            return mouseDragged(mx, my, button, 0, 0);
        }
        return false;
    }

    private boolean clickRow(double my) {
        int y = listY() + 4 - (int) listScroll;
        if (tab == Tab.JOURNAL) {
            for (JournalRow r : pages) {
                if (my >= y && my < y + r.height) {
                    click();
                    if (r.page != null) {
                        opened = r.page;
                        bodyScroll = 0;
                    } else if (!foldedPages.remove(r.section)) {
                        foldedPages.add(r.section);
                    }
                    rebuildWidgets();
                    return true;
                }
                y += r.height;
            }
            return false;
        }
        for (Row r : rows) {
            if (my >= y && my < y + r.height) {
                click();
                if (r.k != null) select(r.k);
                else if (!folded.remove(r.stage)) folded.add(r.stage);
                rebuildWidgets();
                return true;
            }
            y += r.height;
        }
        return false;
    }

    private void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(mx, my, button, dx, dy);
        if (dragging) {
            listScroll = (my - listY() - 10) / Math.max(1, listH() - 20) * (listHeight - listH() + 8);
            clampScroll();
        } else { // верхнюю границу поставит отрисовка
            bodyScroll = Math.max(0, (my - areaY - 10) / Math.max(1, areaH - 20) * bodyHeight);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = null;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (inList(mx, my)) {
            listScroll -= sy * 20;
            clampScroll();
        } else {
            bodyScroll = Math.max(0, bodyScroll - sy * 16);
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        boolean typing = getFocused() instanceof EditBox;
        if (typing && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            saveNote();
            setFocused(null);
            return true;
        }
        if (super.keyPressed(key, scan, modifiers)) return true;
        if (!typing && (TabletClient.KEY.matches(key, scan) || minecraft.options.keyInventory.matches(key, scan))) {
            onClose();
            return true;
        }
        return false;
    }

    /** Любое закрытие: Esc, смерть, переход в рецепты JEI. */
    @Override
    public void removed() {
        saveNote();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // --- для dev-скриншотов ---

    void devSearch(String text) {
        if (search != null) search.setValue(text);
    }

    void devSelect(String id) {
        select(ClientKnowledge.index().get(id));
        reveal = true;
        rebuildWidgets();
    }

    void devFold(int stage) {
        folded.add(stage);
        rebuildWidgets();
    }

    void devNote(String text) {
        if (note != null) note.setValue(text);
        saveNote();
    }

    /** Кнопка или вкладка планшета. Нажатая и выбранная — тёплый коричневый. */
    private final class TabletButton extends AbstractButton {
        private final String sprite;
        private final BooleanSupplier chosen;
        private final Runnable action;

        TabletButton(int x, int y, int w, int h, Component text, String sprite, BooleanSupplier chosen, Runnable action) {
            super(x, y, w, h, text);
            this.sprite = sprite;
            this.chosen = chosen;
            this.action = action;
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            TabletTheme t = theme();
            String hover = isHoveredOrFocused() ? "_hover" : "";
            String state = sprite.equals("tab") ? chosen.getAsBoolean() ? "_selected" : hover
                    : !active ? "_disabled" : isHovered() && minecraft.mouseHandler.isLeftPressed() ? "_pressed" : hover;
            t.draw(g, sprite + state, getX(), getY(), getWidth(), getHeight());
            renderString(g, font, !active ? t.dim : chosen.getAsBoolean() || isHoveredOrFocused() ? t.title : t.text);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }
}
