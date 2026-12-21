package dev.rezus.vivacore.shop;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * Строка конфига {@code shop.entries}: {@code sell|minecraft:andesite|64|4|8} — режим (sell: автомат продаёт игроку,
 * buy: покупает у игрока), предмет, штук за сделку, цена в шпорах (spur = 1, bevel = 8, sprocket = 16, cog = 64,
 * crown = 512, sun = 4096), сделок на игрока за игровой день (0 — без лимита).
 */
public record ShopEntry(boolean sell, ResourceLocation item, int count, int spurs, int dailyLimit) {
    /** Монеты Numismatics по убыванию: имя в NBT и цена в шпорах. */
    public static final String[] COINS = {"sun", "crown", "cog", "sprocket", "bevel", "spur"};
    public static final int[] COIN_VALUES = {4096, 512, 64, 16, 8, 1};

    @Nullable
    public static ShopEntry parse(String line) {
        String[] p = line.trim().split("\\|");
        if (p.length != 5) return null;
        String mode = p[0].trim().toLowerCase(Locale.ROOT);
        if (!mode.equals("sell") && !mode.equals("buy")) return null;
        ResourceLocation id = ResourceLocation.tryParse(p[1].trim());
        try {
            int count = Integer.parseInt(p[2].trim()), spurs = Integer.parseInt(p[3].trim()), limit = Integer.parseInt(p[4].trim());
            if (id == null || count < 1 || count > 64 || spurs < 1 || limit < 0) return null;
            return new ShopEntry(mode.equals("sell"), id, count, spurs, limit);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Цена монетами, жадно от крупных: 100 шпор → 1 cog, 2 sprocket, 0 bevel, 4 spur. */
    public static int[] coins(int spurs) {
        int[] out = new int[COINS.length];
        for (int i = 0; i < COINS.length; i++) {
            out[i] = spurs / COIN_VALUES[i];
            spurs %= COIN_VALUES[i];
        }
        return out;
    }
}
