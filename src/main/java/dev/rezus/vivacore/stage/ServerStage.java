package dev.rezus.vivacore.stage;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.compat.AStagesBridge;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Стадия сервера 1–5 (1 «Рождение» … 4 «Понимание», 5 — Этап 2). Хранится в AStages как серверные стадии
 * {@link Stages#NAMES}: открыты все стадии от первой до текущей. Все проверки стадии в Viva Core — только через
 * {@link #get}. Тесты 31, 32.
 */
public final class ServerStage {
    private ServerStage() {}

    public static final int MIN = 1;
    public static final int MAX = 5;
    /** «Понимание» (латунь): с неё — полные круги зон влияния, заражение и лаборатория. */
    public static final int UNDERSTANDING = 4;

    /** Текущая стадия сервера. Единственная точка чтения стадии. */
    public static int get(MinecraftServer server) {
        for (int i = MAX; i > MIN; i--) if (AStagesBridge.hasServerStage(Stages.name(i))) return i;
        return MIN;
    }

    public static void set(MinecraftServer server, int stage) {
        int to = Mth.clamp(stage, MIN, MAX);
        Set<String> add = new LinkedHashSet<>(), remove = new LinkedHashSet<>();
        for (int i = MIN; i <= MAX; i++) {
            String name = Stages.name(i);
            boolean has = AStagesBridge.hasServerStage(name);
            if (i <= to && !has) add.add(name);
            if (i > to && has) remove.add(name);
        }
        AStagesBridge.addServerStages(add);
        AStagesBridge.removeServerStages(remove);
    }

    /** Запуск мира: первая стадия открыта всегда; стадию из старого хранилища Viva Core (до задачи 12) переносим один раз. */
    public static void onServerStarted(MinecraftServer server) {
        if (AStagesBridge.hasServerStage(Stages.name(MIN))) return;
        Legacy old = server.overworld().getDataStorage().get(Legacy.FACTORY, Legacy.ID);
        int stage = old == null ? MIN : old.stage;
        set(server, Math.max(stage, get(server)));
        if (old != null) VivaCore.LOGGER.info("Viva Core: стадия сервера {} перенесена в AStages", stage);
    }

    /** Хранилище стадии до AStages (задача 8) — только чтение для переноса. */
    private static final class Legacy extends SavedData {
        static final String ID = "vivacore_stage";
        static final SavedData.Factory<Legacy> FACTORY = new SavedData.Factory<>(Legacy::new, Legacy::load, null);
        int stage = MIN;

        static Legacy load(CompoundTag tag, HolderLookup.Provider registries) {
            Legacy d = new Legacy();
            d.stage = Mth.clamp(tag.getInt("stage"), MIN, MAX);
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putInt("stage", stage);
            return tag;
        }
    }
}
