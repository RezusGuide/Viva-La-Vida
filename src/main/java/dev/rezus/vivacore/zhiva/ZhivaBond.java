package dev.rezus.vivacore.zhiva;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Близость с Живой (attachment vivacore:zhiva_bond, задача 19, п. 11 и 12). Неизменяемая запись, как {@link ZhivaData}.
 * <p>
 * Время — наигранное игроком (тики {@code Stats.PLAY_TIME}): сон и часы сервера его не двигают. Записи до 25.12 читаются:
 * новых полей в них нет, время подарка начнётся с первой проверки ({@link ZhivaCloseness#gift}), очки и облик прежние.
 *
 * @param points   очки близости (копятся всегда, даже пока имплант вынут)
 * @param deeds    дел с прошлого подарка (не больше {@code zhivaBond.giftDeeds})
 * @param giftTime когда был прошлый подарок (−1 — счёт ещё не начат)
 * @param coinTime с какого времени идёт час, за который считаются монеты (−1 — не было)
 * @param coins    сколько монет выдано за этот час
 * @param oldLook  игрок выбрал старый облик Живы в диалогах (портреты «до правды» и после неё)
 */
public record ZhivaBond(int points, int deeds, long giftTime, long coinTime, int coins, boolean oldLook) {
    public static final ZhivaBond DEFAULT = new ZhivaBond(0, 0, -1, -1, 0, false);

    public static final Codec<ZhivaBond> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("points", 0).forGetter(ZhivaBond::points),
            Codec.INT.optionalFieldOf("deeds", 0).forGetter(ZhivaBond::deeds),
            Codec.LONG.optionalFieldOf("gift_time", -1L).forGetter(ZhivaBond::giftTime),
            Codec.LONG.optionalFieldOf("coin_time", -1L).forGetter(ZhivaBond::coinTime),
            Codec.INT.optionalFieldOf("coins", 0).forGetter(ZhivaBond::coins),
            Codec.BOOL.optionalFieldOf("old_look", false).forGetter(ZhivaBond::oldLook)
    ).apply(i, ZhivaBond::new));

    /** Клиенту нужны только очки и облик. Порядок полей — как до 25.12: клиент со старым jar читает пакет без ошибки. */
    public static final StreamCodec<ByteBuf, ZhivaBond> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ZhivaBond::points,
            ByteBufCodecs.VAR_LONG, b -> -1L,
            ByteBufCodecs.VAR_LONG, b -> -1L,
            ByteBufCodecs.VAR_INT, b -> 0,
            ByteBufCodecs.BOOL, ZhivaBond::oldLook,
            (points, giftDay, coinDay, coinsToday, old) -> new ZhivaBond(points, 0, -1, -1, 0, old));

    public ZhivaBond withPoints(int p) {
        return new ZhivaBond(p, deeds, giftTime, coinTime, coins, oldLook);
    }

    public ZhivaBond withDeeds(int n) {
        return new ZhivaBond(points, n, giftTime, coinTime, coins, oldLook);
    }

    /** Подарок отдан (или счёт начат): дела с нуля, час с этого времени. */
    public ZhivaBond withGift(int deedsLeft, long time) {
        return new ZhivaBond(points, deedsLeft, time, coinTime, coins, oldLook);
    }

    public ZhivaBond withCoins(long time, int n) {
        return new ZhivaBond(points, deeds, giftTime, time, n, oldLook);
    }

    public ZhivaBond withOldLook(boolean old) {
        return new ZhivaBond(points, deeds, giftTime, coinTime, coins, old);
    }
}
