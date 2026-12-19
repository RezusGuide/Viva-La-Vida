package dev.rezus.vivacore.shop;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Выдать игроку монеты Numismatics крупными: 20 шпор → одна по 16 и четыре шпоры. Без Numismatics — ничего. */
public final class Coins {
    private Coins() {}

    /** @return false — монет в игре нет */
    public static boolean give(ServerPlayer p, int spurs) {
        int[] n = ShopEntry.coins(spurs);
        for (int i = 0; i < n.length; i++) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("numismatics", ShopEntry.COINS[i]);
            if (!BuiltInRegistries.ITEM.containsKey(id)) return false;
            if (n[i] == 0) continue;
            ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(id), n[i]);
            if (!p.getInventory().add(s)) p.drop(s, false);
        }
        return true;
    }
}
