package dev.rezus.vivacore.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rezus.vivacore.compat.Ragdolls;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Клавиша «падать тряпкой: вкл/выкл». Без мода ragdoll клавиши нет. */
final class RagdollClient {
    private RagdollClient() {}

    /** Num +: в сборке не занята ни одним модом (docs/keys.md). */
    static final KeyMapping KEY = new KeyMapping("key.vivacore.ragdoll", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_KP_ADD, "key.categories.vivacore");

    static void init(IEventBus modBus, IEventBus bus) {
        if (!Ragdolls.loaded()) return;
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));
        bus.addListener((ClientTickEvent.Post e) -> {
            while (KEY.consumeClick()) {
                var connection = Minecraft.getInstance().getConnection();
                if (connection != null && connection.hasChannel(Ragdolls.Toggle.TYPE)) PacketDistributor.sendToServer(new Ragdolls.Toggle());
            }
        });
    }
}
