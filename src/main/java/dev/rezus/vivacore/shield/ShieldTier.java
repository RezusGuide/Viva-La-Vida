package dev.rezus.vivacore.shield;

import dev.rezus.vivacore.VivaConfig;

/** Уровень щита: имя блока и индекс в конфиге {@code shield.<small|medium|large>}. */
public enum ShieldTier {
    SMALL("shield_small"),
    MEDIUM("shield_medium"),
    LARGE("shield_large");

    private final String id;

    ShieldTier(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    /** Зона в чанках от чанка щита (1 → 3×3 чанка). */
    public int chunkRadius() {
        return VivaConfig.shieldChunkRadius(ordinal());
    }

    public double stressPerRpm() {
        return VivaConfig.shieldStress(ordinal());
    }

    public int stage() {
        return VivaConfig.shieldStage(ordinal());
    }
}
