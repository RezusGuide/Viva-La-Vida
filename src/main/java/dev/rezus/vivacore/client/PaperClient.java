package dev.rezus.vivacore.client;

import dev.rezus.vivacore.builder.BuilderItems;
import dev.rezus.vivacore.builder.BuilderNetwork;
import dev.rezus.vivacore.builder.Paper;
import dev.rezus.vivacore.VivaCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Экраны бумаг строителя. Общий код зовёт этот класс только на клиенте. */
public final class PaperClient {
    private PaperClient() {}

    static void register(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> ItemProperties.register(BuilderItems.PAPER.get(),
                ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "stamped"),
                (stack, level, entity, seed) -> stack.get(BuilderItems.CONTENT.get()) instanceof Paper p && p.stamped() ? 1 : 0)));
    }

    public static void read(Paper paper) {
        Minecraft.getInstance().setScreen(new PaperScreen(paper));
    }

    public static void form(BuilderNetwork.Form form) {
        Minecraft.getInstance().setScreen(new BuilderFormScreen(form));
    }

    public static void requests(BuilderNetwork.RequestList list) {
        Minecraft.getInstance().setScreen(new BuilderRequestsScreen(list));
    }
}
