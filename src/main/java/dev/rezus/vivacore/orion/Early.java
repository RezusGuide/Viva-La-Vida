package dev.rezus.vivacore.orion;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.builder.Builder;
import dev.rezus.vivacore.journal.Journal;
import dev.rezus.vivacore.orion.block.OrionBlocks;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Рано закончить нельзя (заметка 30, Н1). До стадии {@code orion.finaleStage} терминал кода отвечает «программа ещё не
 * запущена», а Прото-разум спит в оболочке и урона не получает. Дошёл до лаборатории или Нексуса раньше — один раз на
 * игрока запись в Летописи и трофей. Номеров в «09 Тесты» нет — {@code OrionGameTests.early*}.
 */
public final class Early {
    private Early() {}

    /** Прото-разум Spore. Мода может не быть — сравниваем по id. */
    public static final ResourceLocation PROTO = ResourceLocation.fromNamespaceAndPath("spore", "proto");
    /** Отметка близ границы постройки: внутрь до стадии 4 не попасть, трофей дают и у стены. */
    private static final int NEAR = 6;

    /** Финал Земли ещё закрыт стадией. */
    public static boolean tooEarly(MinecraftServer server) {
        return ServerStage.get(server) < VivaConfig.orionFinaleStage();
    }

    public static boolean isProto(Entity e) {
        return PROTO.equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));
    }

    /** Спящего не ранить ничем, кроме /kill и бездны. */
    public static void onDamage(LivingIncomingDamageEvent event) {
        MinecraftServer server = event.getEntity().getServer();
        if (server == null || !isProto(event.getEntity()) || !tooEarly(server)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setCanceled(true);
        if (event.getSource().getEntity() instanceof ServerPlayer p) {
            p.displayClientMessage(Component.translatable("vivacore.finale.proto.asleep"), true);
        }
    }

    /** Раз в две секунды: подсказки наступившей стадии и кто дошёл до лаборатории или Нексуса раньше срока. */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 40 != 11) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (!Builder.is(p) && !p.isSpectator()) Journal.checkHints(p);
        var boxes = Structures.cache(server).boxes();
        if (boxes.isEmpty() || !tooEarly(server)) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) visit(p);
    }

    /** Игрок у стен лаборатории или Нексуса до срока. @return выдан ли трофей сейчас */
    public static boolean visit(ServerPlayer p) {
        if (Builder.untouchable(p) || !p.isAlive() || p.level().dimension() != Level.OVERWORLD || !tooEarly(p.server)) return false;
        for (var b : Structures.cache(p.server).boxes()) {
            if (b.type() != SiteType.CRASH && b.box().inflatedBy(NEAR).isInside(p.blockPosition())) return reward(p);
        }
        return false;
    }

    /** Запись и трофей — один раз на игрока; отметка — сама запись. */
    static boolean reward(ServerPlayer p) {
        Journal.Entry entry = Journal.next(p, Journal.EARLY);
        if (entry == null || !Journal.open(p, entry)) return false;
        ItemStack trophy = trophy(p.getGameProfile().getName());
        if (!p.getInventory().add(trophy)) p.drop(trophy, false);
        return true;
    }

    /** Лампа с дверей лаборатории: обычный блок, его можно повесить дома; имя и подпись остаются, пока он предмет. */
    static ItemStack trophy(String name) {
        ItemStack s = new ItemStack(OrionBlocks.EMERGENCY_LIGHT_RED_ITEM.get());
        s.set(DataComponents.ITEM_NAME, Component.translatable("vivacore.finale.trophy"));
        s.set(DataComponents.LORE, new ItemLore(java.util.List.of(Component.translatable("vivacore.finale.trophy.lore", name))));
        s.set(DataComponents.RARITY, Rarity.RARE);
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }
}
