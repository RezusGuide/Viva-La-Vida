package dev.rezus.vivacore.planets;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.zhiva.ZhivaVoice;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Скафандры Northstar служат дольше (геймдизайнер, 31.12): стая ломала новый железный за минуту, а без одной части — удушье.
 * Делим сам износ, а не поднимаем прочность: так действует и на рубаку Spore, который бьёт по броне напрямую, и на уже
 * сделанные скафандры, и число меняется в настройках мира. Дробная часть — случаем: 1 при делителе 4 — раз из четырёх.
 */
public final class SuitWear {
    private SuitWear() {}

    private static final TagKey<Item> SUITS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("northstar", "oxygen_sealing"));
    private static final String WARNED = "vivacore_suit_worn";

    private static boolean suit(ItemStack s) {
        return s.is(SUITS) && BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("northstar");
    }

    /** Из миксина: сколько износа достанется предмету. */
    public static int wear(ItemStack stack, int amount) {
        return amount <= 0 || !suit(stack) ? amount : share(amount, VivaConfig.planetsSuitDurability(), Math.random());
    }

    static int share(int amount, double times, double roll) {
        double part = amount / Math.max(1, times);
        int whole = (int) part;
        return whole + (roll < part - whole ? 1 : 0);
    }

    /** Раз в секунду на планете: у какой-то части мало прочности — Жива говорит один раз, пока не починят. */
    static void check(ServerPlayer p) {
        boolean worn = false;
        for (ItemStack s : p.getArmorSlots()) worn |= suit(s) && worn(s.getDamageValue(), s.getMaxDamage());
        var data = p.getPersistentData();
        if (!worn) data.remove(WARNED);
        else if (!data.getBoolean(WARNED) && ZhivaVoice.dialog(p, "worried", "vivacore.zhiva.suit.worn")) data.putBoolean(WARNED, true);
    }

    static boolean worn(int damage, int max) {
        return max > 0 && max - damage <= max * 0.2;
    }
}
