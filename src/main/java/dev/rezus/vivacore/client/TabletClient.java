package dev.rezus.vivacore.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.knowledge.Tablet;
import dev.rezus.vivacore.knowledge.net.TabletNetwork;
import dev.rezus.vivacore.zhiva.ZhivaState;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Планшет на клиенте: клавиша, вид предмета, открытие экрана по данным сервера. */
public final class TabletClient {
    private TabletClient() {}

    /** O: в сборке свободна (JEI берёт Ctrl+O и только в окнах), I занята в редакторе FTB Quests. */
    static final KeyMapping KEY = new KeyMapping("key.vivacore.tablet", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, "key.categories.vivacore");

    static void init(IEventBus modBus, IEventBus bus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> ItemProperties.register(VivaRegistries.TABLET.get(),
                ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "revealed"), (stack, level, entity, seed) -> revealed() ? 1 : 0)));
        bus.addListener((ClientTickEvent.Post e) -> {
            while (KEY.consumeClick()) request(Tablet.PAGE_MAIN);
        });
    }

    /** Правда о Живе открыта у самого игрока: состояние сервер присылает только владельцу. */
    private static boolean revealed() {
        var p = Minecraft.getInstance().player;
        return p != null && p.getData(VivaRegistries.ZHIVA).state() == ZhivaState.REVEALED;
    }

    /** Попросить сервер открыть планшет. */
    static void request(String page) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && connection.hasChannel(TabletNetwork.Open.TYPE)) PacketDistributor.sendToServer(new TabletNetwork.Open(page));
    }

    public static void show(TabletNetwork.State state) {
        Minecraft.getInstance().setScreen(new TabletScreen(state));
    }
}
