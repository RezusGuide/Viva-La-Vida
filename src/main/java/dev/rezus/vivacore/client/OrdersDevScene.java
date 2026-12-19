package dev.rezus.vivacore.client;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Только для разработки: доска заказов. Кадры: -PvivaDevAction=orders -PvivaDevShots=80,120,150. */
final class OrdersDevScene {
    private OrdersDevScene() {}

    static void tick(Minecraft mc, MinecraftServer server, int t) {
        switch (t) {
            case 40 -> server.execute(() -> {
                var p = server.getPlayerList().getPlayer(mc.player.getUUID());
                var src = p.createCommandSourceStack().withPermission(4).withSuppressedOutput();
                for (String c : new String[] {"viva admin stage set 3", "kill @e[type=!player]", "execute positioned over world_surface run tp @s ~ ~ ~ 0 25", "viva admin board place", "viva admin board reroll", "time set day"}) {
                    server.getCommands().performPrefixedCommand(src, c);
                }
                p.getInventory().clearContent();
                for (var i : new net.minecraft.world.item.Item[] {Items.BREAD, Items.COAL, Items.IRON_INGOT, Items.COD, Items.OAK_LOG, Items.WHITE_WOOL, Items.LANTERN}) {
                    p.getInventory().add(new ItemStack(i, 32));
                }
            });
            case 60 -> {
                mc.getWindow().setWindowed(1280, 720);
                mc.options.guiScale().set(2);
                mc.resizeDisplay();
            }
            case 100, 140 -> server.execute(() -> {
                var p = server.getPlayerList().getPlayer(mc.player.getUUID());
                dev.rezus.vivacore.orders.Orders.open(p, p.position(), t == 140);
            });
            case 130 -> {
                mc.options.guiScale().set(3);
                mc.resizeDisplay();
            }
            default -> { }
        }
    }
}
