package dev.rezus.vivacore.client;

import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.army.ArmyEntities;
import dev.rezus.vivacore.army.MachineType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Только клиент: рендереры сущностей Viva Core. */
public final class VivaClient {
    private VivaClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(VivaClient::onRegisterRenderers);
        modBus.addListener(ElderHatLayer::register);
        modBus.addListener(ArmyParticleProviders::register);
        modBus.addListener((net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional e) -> e.register(MissileRenderer.MODEL));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Tracers::onClientTick);
        // кот-строитель кота не заводит: окно «как назвать кота» ему не показываем
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ScreenEvent.Opening e) -> {
            if (e.getNewScreen() != null && e.getNewScreen().getClass().getName().equals("local.borya.Naming")
                    && dev.rezus.vivacore.builder.Builder.is(net.minecraft.client.Minecraft.getInstance().player)) e.setCanceled(true);
        });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Tracers::onRenderLevel);
        TabletClient.init(modBus, net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        RagdollClient.init(modBus, net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        PaperClient.register(modBus);
        KnowledgeClient.init(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        EventHud.init(modBus, net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        ZhivaDialogHud.init(modBus, net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        ReputationHud.init(modBus, net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        DevScreenshots.initIfEnabled();
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        for (MachineType mt : MachineType.values()) {
            if (mt == MachineType.SWARM_UNIT) {
                event.registerEntityRenderer(ArmyEntities.type(mt), MachineRenderer.Swarm::new);
            } else if (mt == MachineType.MECH_TITAN) {
                event.registerEntityRenderer(ArmyEntities.type(mt), MechTitanRenderer::new);
            } else {
                event.registerEntityRenderer(ArmyEntities.type(mt), ctx -> new MachineRenderer(ctx, mt));
            }
        }
        event.registerEntityRenderer(ArmyEntities.PROJECTILE.get(), OrionProjectileRenderer::new);
        event.registerEntityRenderer(dev.rezus.vivacore.missile.MissileRegistry.MISSILE.get(), MissileRenderer::new);
        event.registerBlockEntityRenderer(VivaRegistries.ORION_DOOR_BE.get(), OrionDoorRenderer::create);
        event.registerBlockEntityRenderer(dev.rezus.vivacore.shield.ShieldRegistry.BLOCK_ENTITY.get(), ShieldRenderer::new);
    }
}
