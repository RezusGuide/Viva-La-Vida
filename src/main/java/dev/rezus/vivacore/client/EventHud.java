package dev.rezus.vivacore.client;

import dev.rezus.vivacore.VivaClientConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.events.EventNetwork;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * Плашки ивентов внизу справа: иконка, сколько осталось и тонкая полоска времени, без надписей (Батыр, 15.12: полосы
 * босса не понравились). Название ивента — в чате при старте и в /viva admin event list.
 */
public final class EventHud {
    private EventHud() {}

    static final int WIDTH = 46, HEIGHT = 20, GAP = 2, MARGIN = 4;
    private static final ResourceLocation BLOOD_MOON = ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "event/blood_moon");
    private static final ResourceLocation SPRING = ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "tablet/warm/emblem_" + VivaClientConfig.DEFAULT_EMBLEM);
    private static final int DAY = 24000, HOUR = 1000;

    private static List<EventNetwork.Entry> entries = List.of();

    public static void update(List<EventNetwork.Entry> list) {
        entries = List.copyOf(list);
    }

    static List<EventNetwork.Entry> entries() {
        return entries;
    }

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((RegisterGuiLayersEvent e) ->
                e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "events"), EventHud::render));
        gameBus.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> entries = List.of());
    }

    /** Сколько осталось цифрами: «3д», на последнем дне — игровые часы «14ч», меньше часа — «<1ч». */
    static Component remaining(int ticks) {
        if (ticks > DAY) return Component.translatable("vivacore.event.hud.days", (ticks + DAY - 1) / DAY);
        if (ticks >= HOUR) return Component.translatable("vivacore.event.hud.hours", (ticks + HOUR - 1) / HOUR);
        return Component.translatable("vivacore.event.hud.under_hour");
    }

    private static int color(String kind) {
        return switch (kind) {
            case "zombie" -> 0xFF6FBF4A;
            case "raid", "bloodmoon" -> 0xFFD8302A;
            case "boss" -> 0xFFA24DE0;
            case "spring" -> 0xFFF2C230;
            default -> 0xFFFFFFFF;
        };
    }

    private static void icon(GuiGraphics g, Minecraft mc, EventNetwork.Entry e, int x, int y) {
        switch (e.kind()) {
            case "bloodmoon" -> g.blitSprite(BLOOD_MOON, x, y, 16, 16);
            case "spring" -> g.blitSprite(SPRING, x, y, 16, 16);
            case "zombie" -> g.renderItem(new ItemStack(Items.ZOMBIE_HEAD), x, y);
            case "raid" -> g.renderItem(Raid.getLeaderBannerInstance(mc.level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN)), x, y);
            default -> {
                ResourceLocation id = ResourceLocation.tryParse(e.icon());
                SpawnEggItem egg = id == null ? null : SpawnEggItem.byId(BuiltInRegistries.ENTITY_TYPE.get(id));
                g.renderItem(new ItemStack(egg != null ? egg : Items.WITHER_SKELETON_SKULL), x, y);
            }
        }
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (entries.isEmpty() || mc.options.hideGui || mc.level == null) return;
        int x = g.guiWidth() - MARGIN - WIDTH;
        int y = g.guiHeight() - MARGIN - HEIGHT;
        for (EventNetwork.Entry e : entries) {
            g.fill(x, y, x + WIDTH, y + HEIGHT, 0x90000000);
            icon(g, mc, e, x + 2, y + 1);
            Component text = remaining(e.remaining());
            g.drawString(mc.font, text, x + WIDTH - 3 - mc.font.width(text), y + 5, 0xFFFFFFFF, true);
            // полоска времени: сколько осталось от всего
            int bar = WIDTH - 4, filled = Math.round(bar * Math.min(1f, (float) e.remaining() / Math.max(1, e.total())));
            g.fill(x + 2, y + HEIGHT - 3, x + 2 + bar, y + HEIGHT - 2, 0x60FFFFFF);
            g.fill(x + 2, y + HEIGHT - 3, x + 2 + filled, y + HEIGHT - 2, color(e.kind()));
            y -= HEIGHT + GAP;
        }
    }
}
