package dev.rezus.vivacore.client;

import dev.rezus.vivacore.orders.Order;
import dev.rezus.vivacore.orders.OrdersNetwork;
import dev.rezus.vivacore.orders.OrdersRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.network.PacketDistributor;

/** Заказы деревни: доска или староста. Картинки — тёплая тема Летописи: деревня о технике не знает. */
public final class OrdersScreen extends Screen {
    private static final TabletTheme T = TabletTheme.WARM;
    private static final int ROW = 54, LINE = 10, BUTTON_W = 78;
    /** Заводской заказ: выше остальных строк и всегда первый. */
    private static final int FACTORY = 102;

    private OrdersNetwork.State data;
    private final List<Button> buttons = new ArrayList<>();
    private Map<String, ResourceLocation> faces = Map.of();

    /** Р3: чьи заказы, от сервера; пока не пришло — лица по номеру заказа. */
    public static void authors(Map<String, String> authors) {
        VillagePortraits.authors(authors);
    }
    private int left, top, w, h;
    private double scroll;

    private OrdersScreen(OrdersNetwork.State data) {
        super(Component.translatable(data.elder() ? "vivacore.orders.title.elder" : "vivacore.orders.title"));
        this.data = data;
    }

    public static void show(OrdersNetwork.State s) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof OrdersScreen open && open.data.elder() == s.elder()) {
            open.data = s;
            open.rebuildWidgets();
        } else {
            mc.setScreen(new OrdersScreen(s));
        }
    }

    @Override
    protected void init() {
        w = Mth.clamp(width - 16, 280, 380);
        h = Mth.clamp(content() + 46, 120, height - 12);
        left = (width - w) / 2;
        top = (height - h) / 2 + 2;
        faces = VillagePortraits.residents(data.rows().stream().map(OrdersNetwork.Row::id).toList());
        buttons.clear();
        for (OrdersNetwork.Factory f : data.factory()) {
            buttons.add(addRenderableWidget(new RowButton(Component.translatable("vivacore.orders.button.give"), f.mine() > 0,
                    b -> PacketDistributor.sendToServer(new OrdersNetwork.Press(dev.rezus.vivacore.orders.FactoryOrders.BUTTON)))));
        }
        for (OrdersNetwork.Row r : data.rows()) {
            buttons.add(addRenderableWidget(new RowButton(label(r), active(r), b -> PacketDistributor.sendToServer(new OrdersNetwork.Press(r.id())))));
        }
        place();
    }

    private static boolean active(OrdersNetwork.Row r) {
        return !r.done() && (r.type() == Order.Type.DELIVER.ordinal() || r.have() >= r.count());
    }

    private static Component label(OrdersNetwork.Row r) {
        String key = r.done() ? "done" : r.type() == Order.Type.DELIVER.ordinal() ? r.have() > 0 ? "again" : "take" : "give";
        return Component.translatable("vivacore.orders.button." + key);
    }

    private int viewY() {
        return top + 20;
    }

    private int viewH() {
        return h - 44;
    }

    /** Высота заводского заказа вместе с отступом; нет его — 0. */
    private int head() {
        return data.factory().size() * (FACTORY + 2);
    }

    private int content() {
        return head() + data.rows().size() * (ROW + 2);
    }

    private void place() {
        scroll = Mth.clamp(scroll, 0, Math.max(0, content() - viewH()));
        for (int i = 0; i < buttons.size(); i++) {
            Button b = buttons.get(i);
            int n = i - data.factory().size(); // первая кнопка — заводского заказа
            int y = viewY() - (int) scroll + (n < 0 ? FACTORY - 22 : head() + n * (ROW + 2) + ROW - 22);
            b.setPosition(left + w - 18 - BUTTON_W, y);
            b.visible = y >= viewY() && y + 18 <= viewY() + viewH();
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        T.draw(g, "frame", left, top, w, h);
        int pw = font.width(title) + 44;
        T.draw(g, "plaque", (width - pw) / 2, top - 3, pw, 21);
        g.drawCenteredString(font, title, width / 2, top + 4, T.title);
        g.enableScissor(left + 6, viewY(), left + w - 6, viewY() + viewH());
        for (OrdersNetwork.Factory f : data.factory()) factory(g, f, viewY() - (int) scroll);
        for (int i = 0; i < data.rows().size(); i++) row(g, data.rows().get(i), viewY() + head() + i * (ROW + 2) - (int) scroll);
        g.disableScissor();
        g.drawString(font, Component.translatable("vivacore.orders.today", data.coins(), data.cap()), left + 14, top + h - 21, T.dim);
        Component total = Component.translatable("vivacore.orders.total", data.total());
        g.drawString(font, total, left + w - 14 - font.width(total), top + h - 21, T.dim);
    }

    /** Общая партия: сколько собрано, сколько дней осталось, чем платят и кто сколько внёс. */
    private void factory(GuiGraphics g, OrdersNetwork.Factory f, int y) {
        int x = left + 10, wide = w - 20;
        T.draw(g, "panel", x, y, wide, FACTORY);
        T.draw(g, "medal_open", x + 4, y + 4, 24, 24);
        ItemStack icon = icon(f.item());
        g.renderFakeItem(icon, x + 8, y + 8);
        Component days = f.days() == 0 ? Component.translatable("vivacore.orders.factory.waits") : Component.translatable("vivacore.orders.factory.days", f.days());
        g.drawString(font, days, x + wide - 8 - font.width(days), y + 5, T.accent);
        g.drawString(font, cut(Component.translatable("vivacore.orders.factory." + f.id()), wide - 48 - font.width(days)), x + 33, y + 5, T.title);
        List<FormattedCharSequence> lines = font.split(Component.translatable("vivacore.orders.factory." + f.id() + ".text"), wide - 42);
        for (int i = 0; i < Math.min(2, lines.size()); i++) g.drawString(font, lines.get(i), x + 33, y + 16 + i * LINE, T.dim);
        int bar = wide - 42;
        T.draw(g, "bar", x + 33, y + 38, bar, 7);
        int fill = (int) ((bar - 4L) * f.have() / f.count());
        if (fill > 1) T.draw(g, "bar_fill", x + 35, y + 40, fill, 3);
        g.drawString(font, cut(Component.translatable("vivacore.orders.goal.bring", name(f.item(), icon), f.have(), f.count()), bar), x + 33, y + 48, T.text);
        int max = wide - BUTTON_W - 46;
        g.drawString(font, cut(Component.translatable("vivacore.orders.factory.pay", f.coins(), f.bonus()), bar), x + 33, y + 59, T.accent);
        g.drawString(font, cut(Component.translatable("vivacore.orders.factory.belt"), bar), x + 33, y + 69, T.dim);
        g.drawString(font, cut(givers(f), max), x + 33, y + 80, T.dim);
        g.drawString(font, cut(Component.translatable("vivacore.orders.factory.mine", f.mine(), f.given()), max), x + 33, y + 90, f.mine() > 0 ? T.accent : T.text);
    }

    private static Component givers(OrdersNetwork.Factory f) {
        return f.by().isEmpty() ? Component.translatable("vivacore.orders.factory.nobody")
                : Component.translatable("vivacore.orders.factory.by", f.by().stream().map(n -> n.title().getString() + " " + n.amount()).collect(java.util.stream.Collectors.joining(", ")));
    }

    private String cut(Component text, int max) {
        String s = text.getString();
        return font.width(s) <= max ? s : font.plainSubstrByWidth(s, max - font.width("…")) + "…";
    }

    private void row(GuiGraphics g, OrdersNetwork.Row r, int y) {
        int x = left + 10, wide = w - 20;
        T.draw(g, "panel", x, y, wide, ROW);
        T.draw(g, r.done() ? "medal_known" : "medal_open", x + 4, y + 4, 24, 24);
        g.renderFakeItem(icon(r), x + 8, y + 8);
        ResourceLocation face = faces.get(r.id());
        if (face != null) g.blit(face, x + 5, y + 29, 0, 0, 22, 22, 22, 22);
        boolean titled = Language.getInstance().has("vivacore.orders." + r.id());
        g.drawString(font, titled ? Component.translatable("vivacore.orders." + r.id()) : goal(r), x + 33, y + 5, r.done() ? T.dim : T.title);
        Component coins = Component.translatable("vivacore.orders.pay", r.spurs());
        g.drawString(font, coins, x + wide - 8 - font.width(coins), y + 5, T.accent);
        int ty = y + 16;
        if (titled) {
            List<FormattedCharSequence> lines = font.split(Component.translatable("vivacore.orders." + r.id() + ".text"), wide - 42);
            for (int i = 0; i < Math.min(2, lines.size()); i++, ty += LINE) g.drawString(font, lines.get(i), x + 33, ty, T.dim);
        }
        int max = wide - BUTTON_W - 46;
        String goal = goal(r).getString();
        if (font.width(goal) > max) goal = font.plainSubstrByWidth(goal, max - font.width("…")) + "…";
        g.drawString(font, goal, x + 33, y + ROW - 14, r.done() || active(r) ? T.accent : T.text);
    }

    private static Component goal(OrdersNetwork.Row r) {
        if (!r.by().isEmpty()) return Component.translatable("vivacore.orders.goal.taken", r.by()); // общая доска: сдал другой
        int have = r.done() ? r.count() : Math.min(r.have(), r.count());
        return switch (Order.Type.values()[r.type()]) {
            case BRING -> Component.translatable("vivacore.orders.goal.bring", name(r), have, r.count());
            case KILL -> Component.translatable("vivacore.orders.goal.kill", name(r), have, r.count());
            case DELIVER -> r.days() > 0 ? Component.translatable("vivacore.orders.goal.deliver.days", r.days(), r.to().getX(), r.to().getZ()) : Component.translatable("vivacore.orders.goal.deliver", r.to().getX(), r.to().getZ());
            case PLACE -> Component.translatable("vivacore.orders.goal.place", name(r), have, r.count());
        };
    }

    /** «#мод:тег» и «мод:*» — своё имя из lang, иначе имя предмета или моба. */
    private static Component name(OrdersNetwork.Row r) {
        Component group = group(r.target());
        if (group != null) return group;
        if (r.type() == Order.Type.KILL.ordinal()) {
            ResourceLocation id = ResourceLocation.tryParse(r.target());
            return id == null ? Component.literal(r.target()) : BuiltInRegistries.ENTITY_TYPE.get(id).getDescription();
        }
        return icon(r).getHoverName();
    }

    @javax.annotation.Nullable
    private static Component group(String target) {
        String key = "vivacore.orders.group." + target.replace("#", "").replace(":*", "").replace(':', '.').replace('/', '.');
        return Language.getInstance().has(key) ? Component.translatable(key) : null;
    }

    private static Component name(String item, ItemStack icon) {
        Component group = group(item);
        return group != null ? group : icon.getHoverName();
    }

    private static ItemStack icon(OrdersNetwork.Row r) {
        if (r.type() == Order.Type.DELIVER.ordinal()) return new ItemStack(OrdersRegistry.PARCEL.get());
        ResourceLocation id = ResourceLocation.tryParse(r.target().replace("#", "").replace("*", ""));
        if (r.type() == Order.Type.KILL.ordinal()) {
            var egg = id == null || r.target().endsWith("*") ? null : SpawnEggItem.byId(BuiltInRegistries.ENTITY_TYPE.get(id));
            return new ItemStack(egg == null ? Items.IRON_SWORD : egg);
        }
        return icon(r.target());
    }

    /** Предмет или по очереди всё из #тега. */
    private static ItemStack icon(String target) {
        ResourceLocation id = ResourceLocation.tryParse(target.replace("#", "").replace("*", ""));
        if (id == null) return ItemStack.EMPTY;
        if (!target.startsWith("#")) return new ItemStack(BuiltInRegistries.ITEM.get(id));
        List<Item> items = new ArrayList<>();
        BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, id)).forEach(i -> items.add(i.value()));
        return items.isEmpty() ? ItemStack.EMPTY : new ItemStack(items.get((int) (System.currentTimeMillis() / 1500 % items.size())));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        if (data.rows().isEmpty() && data.factory().isEmpty()) g.drawCenteredString(font, Component.translatable("vivacore.orders.none"), width / 2, top + h / 2 - 4, T.dim);
        double at = my - viewY() + scroll;
        if (!data.factory().isEmpty() && at < FACTORY && at >= 0 && mx >= left + 10 && mx <= left + w - 20 - BUTTON_W && my >= viewY() && my <= viewY() + viewH()) {
            var f = data.factory().get(0); // полный текст и весь список: в строку они не всегда помещаются
            List<FormattedCharSequence> tip = new ArrayList<>(font.split(Component.translatable("vivacore.orders.factory." + f.id() + ".text"), 220));
            tip.addAll(font.split(Component.translatable("vivacore.orders.factory.rule").withStyle(ChatFormatting.GRAY), 220));
            tip.addAll(font.split(Component.translatable("vivacore.orders.factory.belt").withStyle(ChatFormatting.GRAY), 220));
            tip.addAll(font.split(givers(f).copy().withStyle(ChatFormatting.GRAY), 220));
            g.renderTooltip(font, tip, mx, my);
            return;
        }
        int i = (int) Math.floor((at - head()) / (ROW + 2));
        if (mx < left + 10 || mx > left + w - 20 - BUTTON_W || my < viewY() || my > viewY() + viewH() || i < 0 || i >= data.rows().size()) return;
        var r = data.rows().get(i); // подсказка — только если текст не поместился в две строки или цель обрезана
        Component text = Component.translatable("vivacore.orders." + r.id() + ".text");
        if (!Language.getInstance().has("vivacore.orders." + r.id() + ".text")
                || font.split(text, w - 62).size() <= 2 && font.width(goal(r)) <= w - 66 - BUTTON_W) return;
        List<FormattedCharSequence> tip = new ArrayList<>(font.split(text, 200));
        tip.addAll(font.split(goal(r).copy().withStyle(ChatFormatting.GRAY), 200));
        g.renderTooltip(font, tip, mx, my);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll -= dy * 18;
        place();
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Кнопка в тёплой теме. */
    private final class RowButton extends Button {
        RowButton(Component text, boolean on, OnPress press) {
            super(0, 0, BUTTON_W, 18, text, press, DEFAULT_NARRATION);
            active = on;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            T.draw(g, !active ? "button_disabled" : isHoveredOrFocused() ? "button_hover" : "button", getX(), getY(), getWidth(), getHeight());
            renderString(g, font, !active ? T.dim : isHoveredOrFocused() ? T.title : T.text);
        }
    }
}
