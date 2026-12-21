package dev.rezus.vivacore.client;

import dev.rezus.vivacore.zhiva.ZhivaState;
import dev.rezus.vivacore.zhiva.net.ZhivaNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Только для разработки: окно реплик Живы (задача 19, п. 12) для {@link DevScreenshots}
 * ({@code -PvivaDevAction=zhiva -PvivaDevShots=…}): каждые 60 тиков — новое лицо, сперва пять до правды, потом пять после.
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
        if (t >= 660) {
            if (t == 700) mc.setScreen(new ZhivaTerminalScreen(new ZhivaNetwork.OpenTerminal(net.minecraft.core.BlockPos.ZERO, ZhivaState.IMPLANTED,
                    dev.rezus.vivacore.zhiva.Zhiva.ChipStatus.NONE)));
            return;
        }
        if (t < 60 || t % 60 != 0) return;
        int n = t / 60 - 1;
        String[] face = LINES[n % LINES.length];
        ZhivaState state = n < LINES.length ? ZhivaState.IMPLANTED : ZhivaState.REVEALED;
        say(mc, server, state, face[0], Component.translatable("vivacore.zhiva." + face[1], 5));
    }

    /** Повод и реплика: спокойное, радость, грусть, испуг, злость. */
    private static final String[][] LINES = {{"neutral", "first.name"}, {"happy", "bond.level_up.3"}, {"worried", "bond.warn.zombie"},
            {"fear", "event.outbreak"}, {"anger", "event.noticed"}};

    private static void say(Minecraft mc, MinecraftServer server, ZhivaState state, String occasion, Component text) {
        ZhivaDialogHud.clear(); // прошлая реплика ещё висит
        server(mc, server, p -> {
            dev.rezus.vivacore.zhiva.Zhiva.setState(p, state);
            dev.rezus.vivacore.zhiva.ZhivaCloseness.setOldLook(p, false); // мир мог запомнить прежний облик
            ZhivaNetwork.dialog(p, occasion, text);
        });
    }
}
