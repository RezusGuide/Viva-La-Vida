package dev.rezus.vivacore.client;

/** Что сервер прислал о репутации в деревне. Без клиентских классов: читает и общий код ({@code Reputation.magicAllowed}). */
public final class ClientReputationState {
    private ClientReputationState() {}

    static volatile int value = -1;
    static volatile boolean magicBlocked;

    /** -1 — сервер не прислал (репутация выключена или старый сервер). */
    public static int value() {
        return value;
    }

    public static boolean magicBlocked() {
        return magicBlocked;
    }
}
