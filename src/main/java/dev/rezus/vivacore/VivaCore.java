package dev.rezus.vivacore;

import com.mojang.logging.LogUtils;
import dev.rezus.vivacore.command.VivaCommands;
import dev.rezus.vivacore.home.HomeEvents;
import dev.rezus.vivacore.zhiva.ZhivaEvents;
import dev.rezus.vivacore.zhiva.net.ZhivaNetwork;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Точка входа мода Viva Core. Заметка Obsidian: «06 Viva Core».
 */
@Mod(VivaCore.MOD_ID)
public final class VivaCore {
    public static final String MOD_ID = "vivacore";
    public static final Logger LOGGER = LogUtils.getLogger();

    public VivaCore(IEventBus modBus, ModContainer container) {
        // Все числа функций живут в серверном конфиге: config/vivacore-server.toml (так кладёт NeoForge 21.1.264, проверено в dev)
        container.registerConfig(ModConfig.Type.SERVER, VivaConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, VivaClientConfig.SPEC);
        modBus.addListener(VivaConfig::onConfigLoading);

        dev.rezus.vivacore.army.ArmyRules.init();
        VivaRegistries.register(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            dev.rezus.vivacore.client.VivaClient.init(modBus);
        }
        modBus.addListener(ZhivaNetwork::register);
        modBus.addListener(dev.rezus.vivacore.orion.net.OrionNetwork::register);
        modBus.addListener(dev.rezus.vivacore.army.ArmyNetwork::register);
        modBus.addListener(dev.rezus.vivacore.knowledge.net.KnowledgeNetwork::register);
        modBus.addListener(dev.rezus.vivacore.knowledge.net.TabletNetwork::register);
        modBus.addListener(dev.rezus.vivacore.events.EventNetwork::register);

        NeoForge.EVENT_BUS.addListener(VivaCommands::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(HomeEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(ZhivaEvents::onMount);
        NeoForge.EVENT_BUS.addListener(ZhivaEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(ZhivaEvents::onLogout);
        dev.rezus.vivacore.zhiva.ZhivaStory.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.army.Army::onDeath);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.army.Army::onServerTick);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.army.Reach::onDamage);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.army.Army::onLogout);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.army.Army::onServerStopped);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.army.Infection::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) {
                dev.rezus.vivacore.orion.Orion.giveNoteIfNeeded(p);
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) ->
                dev.rezus.vivacore.orion.Orion.forget(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.orion.Early::onDamage);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.orion.Early::onServerTick);
        // знания и стадии сервера (задача 12; тесты 11–13)
        dev.rezus.vivacore.knowledge.KnowledgeEvents.register(NeoForge.EVENT_BUS);
        dev.rezus.vivacore.knowledge.KnowledgePages.register(modBus, NeoForge.EVENT_BUS);
        dev.rezus.vivacore.journal.Journal.register(NeoForge.EVENT_BUS);
        dev.rezus.vivacore.orders.Orders.register(NeoForge.EVENT_BUS);
        dev.rezus.vivacore.builder.Builder.register(NeoForge.EVENT_BUS);
        dev.rezus.vivacore.project.Project.register(NeoForge.EVENT_BUS);
        modBus.addListener(dev.rezus.vivacore.project.ProjectNetwork::register);
        dev.rezus.vivacore.village.Village.register(NeoForge.EVENT_BUS);
        dev.rezus.vivacore.planets.Planets.register(NeoForge.EVENT_BUS);
        dev.rezus.vivacore.compat.AetherGate.register(NeoForge.EVENT_BUS);
        dev.rezus.vivacore.village.npc.Population.register(container, NeoForge.EVENT_BUS); // жители деревни
        modBus.addListener(dev.rezus.vivacore.village.VillageNetwork::register);
        modBus.addListener(dev.rezus.vivacore.builder.BuilderNetwork::register);
        modBus.addListener(dev.rezus.vivacore.project.ProjectTerminalBlock::onCapabilities);
        modBus.addListener(dev.rezus.vivacore.orders.FactoryIntake::onCapabilities);
        modBus.addListener(dev.rezus.vivacore.schematic.SchematicNetwork::register);
        dev.rezus.vivacore.schematic.Schematics.register(NeoForge.EVENT_BUS);
        modBus.addListener(dev.rezus.vivacore.orders.OrdersNetwork::register);
        modBus.addListener(dev.rezus.vivacore.shop.StallNetwork::register);
        // ивенты по командам (задача 14)
        dev.rezus.vivacore.events.Snowfall.register(modBus, NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.events.EventManager::onServerTick);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.events.EventManager::onSleepFinished);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.events.EventManager::onServerStopped);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.events.EventManager::onLogin);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.events.EventSpawns::onFinalizeSpawn);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.events.EventSpawns::onJoin);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.events.BossHuntEvent::onDeath);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.events.DefenceEvent::onDeath);
        dev.rezus.vivacore.events.EventRewards.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, dev.rezus.vivacore.events.BossPace::onDamage);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) -> dev.rezus.vivacore.events.BossPace.forget(e.getEntity()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> dev.rezus.vivacore.events.BossPace.reset());
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.events.MarauderLootGoal::onDrops);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.events.SilentDeath::onDrops);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.events.BloodMoonEvent::onCanSleep);
        // личные коты: реплики о котах других игроков (мод borya_local, необязательный)
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent e) ->
                e.enqueueWork(dev.rezus.vivacore.compat.BoryaBridge::completeAttributes));
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.companion.CatChatter::onServerTick);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.companion.CatChatter::onServerStopped);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.companion.CatReactions::onServerTick);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.companion.CatReactions::onLogout);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.companion.CatReactions::onServerStopped);
        // постройки, стадия, зоны влияния, защита (задача 8; тесты 31, 32, 34)
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent e) ->
                e.enqueueWork(dev.rezus.vivacore.protection.CreateProtection::register));
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.structures.Structures::onServerStarted);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.world.ServerDefaults::onServerStarted);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.zhiva.ZhivaCloseness::onServerTick);
        dev.rezus.vivacore.compat.CyberCapacity.init(NeoForge.EVENT_BUS);
        dev.rezus.vivacore.compat.MobChrome.init(NeoForge.EVENT_BUS);
        dev.rezus.vivacore.compat.MobLeftovers.init(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.shop.Shop::onServerTick);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.shop.Shop::onRightClick);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.shield.Shields::onExplosion);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.shield.Shields::onLivingDestroyBlock);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.shield.Shields::onMobGriefing);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.shield.Shields::onServerStopped);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.shield.Shields::onServerTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) ->
        {
            dev.rezus.vivacore.structures.Structures.onServerStopped();
            dev.rezus.vivacore.army.ArmyLimits.reset();
        });
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.structures.Structures::onServerTick);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.structures.Garrison::onServerTick);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.zones.InfluenceZones::onServerTick);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.zones.Front::onServerTick);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.stage.Milestones::onServerTick);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.zones.Front::onDeath);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.zones.Nexus::onServerTick);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.zones.Nexus::onDamage);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.zones.Nexus::onEffect);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, dev.rezus.vivacore.zones.Nexus::onBreathe);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, dev.rezus.vivacore.zones.Nexus::onDeath);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.zones.InfluenceZones::onPositionCheck);
        if (!FMLEnvironment.production) {
            NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.zones.DevBench::onTickPre);
            NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.zones.DevBench::onTickPost);
            NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.army.CombatBench::onTickPre);
            NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.army.CombatBench::onTickPost);
            NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.army.CombatBench::onJoin);
            NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.army.CombatBench::onLeave);
            NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.army.CombatBench::onExplosion);
        }
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, dev.rezus.vivacore.protection.SporeGuard::onTickPre);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, dev.rezus.vivacore.protection.SporeGuard::onTickPost);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.protection.SporeGuard::onServerTick);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, dev.rezus.vivacore.protection.SporeGuard::onJoin);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.protection.SiteProtection::onBreak);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.protection.SiteProtection::onPlace);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.protection.SiteProtection::onToolModify);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.protection.SiteProtection::onTrample);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.protection.SiteProtection::onUseItem);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.protection.SiteProtection::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.protection.SiteProtection::onExplosion);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.protection.SiteProtection::onLivingDestroyBlock);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.protection.SiteProtection::onMobGriefing);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.protection.SiteProtection::onEnderPearl);
        NeoForge.EVENT_BUS.addListener(dev.rezus.vivacore.protection.SiteProtection::onChorus);
    }
}
