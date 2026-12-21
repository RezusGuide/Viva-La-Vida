package dev.rezus.vivacore.village.npc;

/**
 * Что житель сейчас чувствует — тот же набор, что у кота Бори (форк {@code borya_local}): обычный, рад, сердится, боится,
 * устал, отдыхает. Номер — как у Бори ({@code Friend.expression}), форк рисует по нему глаза, хвост и голову, как у кота.
 * Без форка — своё лицо ({@code client/ResidentFace}). Чувство держится несколько секунд и проходит само.
 */
public enum Emotion {
    NONE(null, 0),
    /** Рад: встреча, еда, открыли дверь, любимое дело. */
    HAPPY("happy", 6),
    /** Сердится: ударили, украли, ворчун ворчит. */
    ANGRY("grumpy", 8),
    /** Боится или удивлён: тревога, кража из банка, чужак. */
    SCARED("normal", 5),
    /** Устал или грустит: не открыли, мокнет под дождём, вечер. */
    TIRED("sleepy", 8),
    /** Отдыхает, спокоен и доволен: сидит в таверне, на скамейке. */
    REST("closed", 6);

    /** Своё лицо без форка ({@code ResidentFace.FACES}); null — обычное лицо жителя. */
    public final String face;
    /** Сколько секунд держится, если не сказано иначе. */
    final int seconds;

    Emotion(String face, int seconds) {
        this.face = face;
        this.seconds = seconds;
    }

    /** Номер выражения у Бори. */
    public int borya() {
        return ordinal();
    }

    public static Emotion of(int i) {
        Emotion[] all = values();
        return i >= 0 && i < all.length ? all[i] : NONE;
    }
}
