package dev.rezus.vivacore.client;

import dev.rezus.vivacore.journal.JournalItems;
import dev.rezus.vivacore.knowledge.Tablet;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

/** Только для разработки: журнал Летописи. Кадры: -PvivaDevAction=journal -PvivaDevShots=110,140,170,200. */
final class JournalDevScene {
    private JournalDevScene() {}

    static void tick(Minecraft mc, MinecraftServer server, int t) {
        switch (t) {
            case 40 -> server.execute(() -> {
                var p = server.getPlayerList().getPlayer(mc.player.getUUID());
                var src = p.createCommandSourceStack().withPermission(4).withSuppressedOutput();
                for (String c : new String[] {"viva admin stage set 4", "viva admin journal clear @p", "viva admin zhiva state @p revealed",
                        "viva admin journal grant @p orion_1", "viva admin journal grant @p orion_4", "viva admin journal grant @p crew_1",
                        "viva admin journal grant @p infected_2", "viva admin journal grant @p lab_1"}) {
                    server.getCommands().performPrefixedCommand(src, c);
                }
                p.getInventory().clearContent();
                JournalItems.all().forEach(i -> p.getInventory().add(new ItemStack(i.get())));
            });
            case 90 -> {
                mc.getWindow().setWindowed(1280, 720);
                mc.options.guiScale().set(2);
                mc.resizeDisplay();
                TabletClient.request(Tablet.PAGE_JOURNAL);
            }
            case 120 -> mc.player.connection.sendUnsignedCommand("viva journal open orion_4");
            case 150 -> {
                mc.options.guiScale().set(3); // 426×240 — тесное окно
                mc.resizeDisplay();
                mc.player.connection.sendUnsignedCommand("viva journal open lab_1");
            }
            case 180 -> {
                mc.options.guiScale().set(2);
                mc.resizeDisplay();
                mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            }
            default -> { }
        }
    }
}
