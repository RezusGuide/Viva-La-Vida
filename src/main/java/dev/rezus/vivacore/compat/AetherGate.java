package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaConfig;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;

/**
 * Вход в рай (Aether) закрыт до космоса (Батыр, 25.12): {@code aether.open = false}. Мод и измерение остаются.
 * <ul>
 * <li>Рамка не зажигается ничем (AetherPortalShapeMixin): настройка самого Aether закрывает воду, но не предмет «готовая рамка».</li>
 * <li>Горящий портал никого не уводит — ни игрока, ни питомца, ни вещь (AetherPortalBlockMixin): отказ раньше, чем мод построит
 * портал на той стороне. Через тот же метод ищут выход рельсы Create.</li>
 * <li>Остальные пути (дом, точка возврата, чужое заклинание) — {@code EntityTravelToDimensionEvent}. Команда {@code /tp} и
 * оператор вне портала проходят.</li>
 * </ul>
 * Выход открыт весь: портал зажигается и работает внутри рая, падение за край возвращает на землю, вошедший в игру там и остаётся.
 */
public final class AetherGate {
    private AetherGate() {}

    public static final ResourceKey<Level> AETHER = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("aether", "the_aether"));
    private static final ResourceLocation FRAME = ResourceLocation.fromNamespaceAndPath("aether", "aether_portal_frame");

    /** Кого сейчас переносит команда: событие команды идёт прямо перед переносом, в том же тике. */
    @Nullable
    private static UUID commanded;
    private static long commandedAt;

    public static void register(IEventBus bus) {
        bus.addListener(AetherGate::onCommand);
        bus.addListener(EventPriority.HIGHEST, AetherGate::onTravel);
        bus.addListener(AetherGate::onRespawn);
        bus.addListener(EventPriority.HIGH, AetherGate::onFrame);
    }

    /**
     * Знание о рае, семь штук. Пока вход закрыт, его нет в Летописи, в доле изученного и на страницах ({@code KnowledgeIndex.shown},
     * {@code ofStage}, {@code skillsOf}) — и у тех, кто его уже изучил. Само знание у них остаётся, вещи работают.
     */
    public static boolean unreachable(String knowledge) {
        return !VivaConfig.aetherOpen() && (knowledge.startsWith("aether_") || knowledge.startsWith("deep_aether") || knowledge.equals("feat_aether"));
    }

    /** Предмет рая: пока вход закрыт, в JEI его нет. */
    public static boolean secret(net.minecraft.world.item.Item item) {
        return !VivaConfig.aetherOpen() && java.util.Set.of("aether", "deep_aether", "aether_villages").contains(BuiltInRegistries.ITEM.getKey(item).getNamespace());
    }

    /** Отсюда туда нельзя. Из самого рая можно всё: это выход. */
    public static boolean closedFrom(Level from) {
        return !VivaConfig.aetherOpen() && from.dimension() != AETHER;
    }

    public static void tell(@Nullable Entity who) {
        if (who instanceof ServerPlayer p) p.displayClientMessage(Component.translatable("vivacore.aether.closed"), true);
    }

    private static void onCommand(EntityTeleportEvent.TeleportCommand e) {
        commanded = e.getEntity().getUUID();
        commandedAt = e.getEntity().level().getGameTime();
    }

    private static void onTravel(EntityTravelToDimensionEvent e) {
        Entity who = e.getEntity();
        if (!e.getDimension().equals(AETHER) || !closedFrom(who.level())) return;
        if (who.getUUID().equals(commanded) && commandedAt == who.level().getGameTime()) return;
        boolean inPortal = who.portalProcess != null && who.portalProcess.isInsidePortalThisTick();
        if (!inPortal && who instanceof ServerPlayer p && p.hasPermissions(2)) return;
        e.setCanceled(true);
        tell(who);
    }

    /** Кровать или точка возврата в раю: умер снаружи — очнётся на земле. Умер там — там же, его вещи рядом. */
    private static void onRespawn(PlayerRespawnPositionEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !closedFrom(p.level()) || e.getDimensionTransition().newLevel().dimension() != AETHER) return;
        e.setDimensionTransition(new DimensionTransition(p.server.overworld(), p, DimensionTransition.DO_NOTHING));
        e.setCopyOriginalSpawnPosition(false);
    }

    private static void onFrame(PlayerInteractEvent.RightClickBlock e) {
        if (e.getLevel().isClientSide() || !closedFrom(e.getLevel()) || !BuiltInRegistries.ITEM.getKey(e.getItemStack().getItem()).equals(FRAME)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
        tell(e.getEntity());
    }
}
