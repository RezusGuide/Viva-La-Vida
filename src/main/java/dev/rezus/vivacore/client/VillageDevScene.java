package dev.rezus.vivacore.client;

import dev.rezus.vivacore.knowledge.Tablet;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

/** Только для разработки: староста и метка деревни. Кадры: -PvivaDevAction=village -PvivaDevShots=90,160,230,290,330. */
final class VillageDevScene {
    private VillageDevScene() {}

    private static void run(Minecraft mc, MinecraftServer server, String... commands) {
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(mc.player.getUUID());
            var src = p.createCommandSourceStack().withPermission(4);
            for (String c : commands) server.getCommands().performPrefixedCommand(src, c);
        });
    }

    private static void talk(Minecraft mc) {
        for (var e : mc.level.entitiesForRendering()) {
            if (e instanceof net.minecraft.world.entity.animal.Cat && e.hasCustomName()) mc.gameMode.interact(mc.player, e, net.minecraft.world.InteractionHand.MAIN_HAND);
        }
    }

    static void tick(Minecraft mc, MinecraftServer server, int t) {
        switch (t) {
            case 40 -> run(mc, server, "viva admin stage set 2", "time set day", "kill @e[type=!player]",
                    "execute positioned over world_surface run tp @s ~ ~ ~ 0 15", "viva admin village set ~240 ~ ~-180", "viva admin village forget @s",
                    "viva admin journal clear @s");
            case 55 -> run(mc, server, "execute rotated 180 0 positioned ^ ^ ^-3 run tp @s ~ ~ ~ 180 0", "viva admin elder place", "tp @s ~ ~ ~3 180 15", "viva admin village info");
            case 60 -> {
                mc.getWindow().setWindowed(1280, 720);
                mc.options.guiScale().set(2);
                mc.resizeDisplay();
            }
            case 100 -> talk(mc);
            case 170 -> {
                if (mc.screen instanceof ElderScreen s) s.mouseClicked(0, 0, 0);
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new dev.rezus.vivacore.village.VillageNetwork.Ask("tale"));
            }
            case 239 -> {
                mc.options.guiScale().set(3);
                mc.resizeDisplay();
            }
            case 250 -> net.neoforged.neoforge.network.PacketDistributor.sendToServer(new dev.rezus.vivacore.village.VillageNetwork.Ask("orders"));
            case 310 -> {
                mc.options.guiScale().set(2);
                mc.resizeDisplay();
                mc.setScreen(null);
                TabletClient.request(Tablet.PAGE_MAIN);
            }
            default -> { }
        }
    }
}
