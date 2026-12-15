package dev.rezus.vivacore.zhiva;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Близость с Живой (attachment vivacore:zhiva_bond, задача 19, п. 11 и 12). Неизменяемая запись, как {@link ZhivaData}.
 *
 * @param points     очки близости (копятся всегда, даже пока имплант вынут)
 * @param giftDay    игровой день последнего подарка (−1 — подарков не было)
 * @param coinDay    игровой день, за который считаются монеты
 * @param coinsToday сколько монет выдано в coinDay
 * @param oldLook    игрок выбрал старый облик Живы в диалогах (портреты «до правды» и после неё)
 */
public record ZhivaBond(int points, long giftDay, long coinDay, int coinsToday, boolean oldLook) {
    public static final ZhivaBond DEFAULT = new ZhivaBond(0, -1, -1, 0, false);

    public static final Codec<ZhivaBond> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("points", 0).forGetter(ZhivaBond::points),
            Codec.LONG.optionalFieldOf("gift_day", -1L).forGetter(ZhivaBond::giftDay),
            Codec.LONG.optionalFieldOf("coin_day", -1L).forGetter(ZhivaBond::coinDay),
            Codec.INT.optionalFieldOf("coins_today", 0).forGetter(ZhivaBond::coinsToday),
            Codec.BOOL.optionalFieldOf("old_look", false).forGetter(ZhivaBond::oldLook)
    ).apply(i, ZhivaBond::new));

    public static final StreamCodec<ByteBuf, ZhivaBond> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ZhivaBond::points,
            ByteBufCodecs.VAR_LONG, ZhivaBond::giftDay,
            ByteBufCodecs.VAR_LONG, ZhivaBond::coinDay,
            ByteBufCodecs.VAR_INT, ZhivaBond::coinsToday,
            ByteBufCodecs.BOOL, ZhivaBond::oldLook,
            ZhivaBond::new);

    public ZhivaBond withPoints(int p) {
        return new ZhivaBond(p, giftDay, coinDay, coinsToday, oldLook);
    }

    public ZhivaBond withGiftDay(long day) {
        return new ZhivaBond(points, day, coinDay, coinsToday, oldLook);
    }

    public ZhivaBond withCoins(long day, int today) {
        return new ZhivaBond(points, giftDay, day, today, oldLook);
    }

    public ZhivaBond withOldLook(boolean old) {
        return new ZhivaBond(points, giftDay, coinDay, coinsToday, old);
    }
}
