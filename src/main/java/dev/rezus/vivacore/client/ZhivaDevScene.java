package dev.rezus.vivacore.client;

import dev.rezus.vivacore.zhiva.ZhivaState;
import dev.rezus.vivacore.zhiva.net.ZhivaNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Только для разработки: окно реплик Живы (задача 19, п. 12) для {@link DevScreenshots}
 * ({@code -PvivaDevAction=zhiva -PvivaDevShots=150,250,350}): 1 — предупреждение до правды, 2 — новый уровень после
 * правды, 3 — тот же повод со старым обликом.
 */
final class ZhivaDevScene {
    private ZhivaDevScene() {}

    private static void server(Minecraft mc, MinecraftServer server, java.util.function.Consumer<ServerPlayer> body) {
        var id = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) body.accept(p);
        });
    }

    static void tick(Minecraft mc, MinecraftServer server, int t) {
        switch (t) {
            case 100 -> server(mc, server, p -> {
                dev.rezus.vivacore.zhiva.Zhiva.setState(p, ZhivaState.IMPLANTED);
                ZhivaNetwork.dialog(p, "worried", Component.translatable("vivacore.zhiva.bond.warn.zombie", 5));
            });
            case 200 -> server(mc, server, p -> {
                dev.rezus.vivacore.zhiva.Zhiva.setState(p, ZhivaState.REVEALED);
                ZhivaNetwork.dialog(p, "happy", Component.translatable("vivacore.zhiva.bond.level_up.3"));
            });
            case 300 -> server(mc, server, p -> {
                dev.rezus.vivacore.zhiva.ZhivaCloseness.setOldLook(p, true);
                ZhivaNetwork.dialog(p, "gift", Component.translatable("vivacore.zhiva.bond.gift"));
            });
            case 400 -> mc.setScreen(new ZhivaTerminalScreen(new ZhivaNetwork.OpenTerminal(net.minecraft.core.BlockPos.ZERO, ZhivaState.IMPLANTED,
                    dev.rezus.vivacore.zhiva.Zhiva.ChipStatus.NONE)));
            default -> { }
        }
    }
}
