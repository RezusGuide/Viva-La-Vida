package dev.rezus.vivacore.client;

import dev.rezus.vivacore.shop.StallNetwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Лавка (21.12): как окно заказов, тёплая тема. Строка — товар, цена в шпорах, остаток на сегодня и кнопка. */
public final class ShopScreen extends Screen {
    private static final TabletTheme T = TabletTheme.WARM;
    private static final int ROW = 30, BUTTON_W = 96;
    /** Порядок как в Stall.Status. */
    private static final String[] STATUS = {"ok", "no_money", "stage", "limit", "reputation", "no_items"};

    private StallNetwork.State data;
    private final List<Button> buttons = new ArrayList<>();
    private int left, top, w, h;
    private double scroll;

    private ShopScreen(StallNetwork.State data) {
        super(Component.translatable(data.barn() ? "vivacore.perk.barn.title" : "vivacore.stall.title"));
        this.data = data;
    }

    public static void show(StallNetwork.State s) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof ShopScreen open && open.data.barn() == s.barn()) {
            open.data = s;
            open.rebuildWidgets();
        } else {
            mc.setScreen(new ShopScreen(s));
        }
    }

    @Override
    protected void init() {
        w = Mth.clamp(width - 16, 280, 380);
        h = Mth.clamp(data.rows().size() * (ROW + 2) + 46, 120, height - 12);
        left = (width - w) / 2;
        top = (height - h) / 2 + 2;
        buttons.clear();
        for (StallNetwork.Row r : data.rows()) {
            boolean ok = r.status() == 0;
            Component label = Component.translatable(ok ? (r.sell() ? "vivacore.stall.buy" : "vivacore.stall.sell") : "vivacore.stall.status." + STATUS[r.status()]);
            buttons.add(addRenderableWidget(new RowButton(label, ok, b -> PacketDistributor.sendToServer(new StallNetwork.Press(r.index())))));
        }
        place();
    }

    private int viewY() {
        return top + 20;
    }

    private int viewH() {
        return h - 44;
    }

    private void place() {
        scroll = Mth.clamp(scroll, 0, Math.max(0, data.rows().size() * (ROW + 2) - viewH()));
        for (int i = 0; i < buttons.size(); i++) {
            Button b = buttons.get(i);
            int y = viewY() + i * (ROW + 2) - (int) scroll + 6;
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
        if (data.closed()) {
            g.drawCenteredString(font, Component.translatable("vivacore.stall.closed"), width / 2, top + h / 2 - 4, T.dim);
        } else if (data.rows().isEmpty()) {
            g.drawCenteredString(font, Component.translatable("vivacore.stall.empty"), width / 2, top + h / 2 - 4, T.dim);
        }
        g.enableScissor(left + 6, viewY(), left + w - 6, viewY() + viewH());
        for (int i = 0; i < data.rows().size(); i++) row(g, data.rows().get(i), viewY() + i * (ROW + 2) - (int) scroll);
        g.disableScissor();
        Component money = data.card() < 0 ? Component.translatable("vivacore.stall.wallet", data.wallet())
                : Component.translatable("vivacore.stall.wallet_card", data.wallet(), data.card());
        g.drawString(font, money, left + 14, top + h - 21, T.dim);
    }

    private void row(GuiGraphics g, StallNetwork.Row r, int y) {
        int x = left + 10, wide = w - 20;
        T.draw(g, "panel", x, y, wide, ROW);
        ResourceLocation id = ResourceLocation.tryParse(r.item());
        ItemStack icon = id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id), r.count());
        g.renderFakeItem(icon, x + 6, y + 7);
        g.renderItemDecorations(font, icon, x + 6, y + 7);
        Component name = Component.translatable(r.sell() ? "vivacore.stall.row.sell" : "vivacore.stall.row.buy", r.count(), icon.getHoverName(), r.price());
        g.drawString(font, name, x + 28, y + 6, r.status() == 0 ? T.title : T.dim);
        Component left = r.left() < 0 ? Component.translatable("vivacore.stall.unlimited") : Component.translatable("vivacore.stall.left", r.left());
        g.drawString(font, left, x + 28, y + 17, T.dim);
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
