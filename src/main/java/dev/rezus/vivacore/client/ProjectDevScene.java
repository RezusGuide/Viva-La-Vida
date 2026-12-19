package dev.rezus.vivacore.client;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

/** Только для разработки: терминал исследований. Кадры: -PvivaDevAction=project -PvivaDevShots=90,120,150,180. */
final class ProjectDevScene {
    private ProjectDevScene() {}

    private static void run(Minecraft mc, MinecraftServer server, String... commands) {
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(mc.player.getUUID());
            var src = p.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            for (String c : commands) server.getCommands().performPrefixedCommand(src, c);
        });
    }

    private static void open(Minecraft mc, MinecraftServer server, boolean press) {
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(mc.player.getUUID());
            var at = p.blockPosition().relative(p.getDirection(), 2);
            p.level().getBlockState(at).useWithoutItem(p.level(), p, new net.minecraft.world.phys.BlockHitResult(at.getCenter(), net.minecraft.core.Direction.UP, at, false));
        });
        if (press) server.execute(() -> net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new dev.rezus.vivacore.project.ProjectNetwork.Press("create:andesite_alloy")));
    }

    static void tick(Minecraft mc, MinecraftServer server, int t) {
        switch (t) {
            case 40 -> run(mc, server, "viva admin stage set 4", "kill @e[type=!player]", "execute positioned over world_surface run tp @s ~ ~ ~ 0 25",
                    "fill ~-3 ~ ~-3 ~3 ~3 ~3 air", "viva admin project reset", "viva admin project place", "time set day", "clear @s", "give @s create:andesite_alloy 640", "give @s create:brass_casing 100",
                    "give @s white_concrete 64");
            case 60 -> {
                mc.getWindow().setWindowed(1280, 720);
                mc.options.guiScale().set(2);
                mc.resizeDisplay();
            }
            case 100 -> open(mc, server, true);
            case 130 -> {
                mc.options.guiScale().set(3);
                mc.resizeDisplay();
                run(mc, server, "viva admin project skip");
                open(mc, server, false);
            }
            case 160 -> {
                run(mc, server, "viva admin project skip", "viva admin project skip", "viva admin project skip");
                open(mc, server, false);
            }
            default -> { }
        }
    }
}
