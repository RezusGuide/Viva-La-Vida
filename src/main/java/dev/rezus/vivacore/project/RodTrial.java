package dev.rezus.vivacore.project;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.knowledge.StageTrial;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.stage.Stages;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Испытание стадии 3 «20 стержней ифрита» (проверка Батыра 21.12, часть C): общий счёт сервера, сдают в терминал на месте
 * крушения — ПКМ или воронкой/Create. Набрано и известно trialPercent (60 %) знаний стадии 3 — стадия 4 открывается
 * сама. Переход 2→3 остаётся ручным. Номера в «09 Тесты» нет — GameTest {@code rodTrial*}.
 */
public final class RodTrial {
    private RodTrial() {}

    public static final int STAGE = 3;

    /** Идёт ли сбор: включено и сервер на стадии 3. */
    public static boolean open(MinecraftServer server) {
        return VivaConfig.ROD_TRIAL_ENABLED.get() && ServerStage.get(server) == STAGE;
    }

    @Nullable
    static Item item() {
        ResourceLocation id = ResourceLocation.tryParse(VivaConfig.ROD_TRIAL_ITEM.get());
        return id != null && BuiltInRegistries.ITEM.containsKey(id) ? BuiltInRegistries.ITEM.get(id) : null;
    }

    public static int need() {
        return VivaConfig.ROD_TRIAL_COUNT.get();
    }

    public static int have(MinecraftServer server) {
        return Data.get(server).count;
    }

    /** Для Летописи: сколько сдано; −1 — испытания сейчас нет. */
    public static int progress(MinecraftServer server) {
        return open(server) ? Math.min(have(server), need()) : -1;
    }

    /** Подходит ли предмет и сколько ещё возьмём. */
    public static int room(MinecraftServer server, ItemStack s) {
        Item it = item();
        if (!open(server) || it == null || !s.is(it)) return 0;
        return Math.max(0, need() - have(server));
    }

    /**
     * Принять до amount стержней. @param p кто сдал; null — воронка или Create
     * @return сколько принято
     */
    public static int give(MinecraftServer server, int amount, @Nullable ServerPlayer p) {
        Data d = Data.get(server);
        int take = Math.min(amount, need() - d.count);
        if (take <= 0 || !open(server)) return 0;
        d.count += take;
        d.setDirty();
        Component who = p == null ? Component.translatable("vivacore.rods.someone") : p.getDisplayName();
        server.getPlayerList().broadcastSystemMessage(Component.translatable("vivacore.rods.given", who, take, d.count, need()), false);
        if (d.count >= need()) {
            if (!advanceIfReady(server)) {
                server.getPlayerList().broadcastSystemMessage(Component.translatable("vivacore.rods.knowledge_left",
                        StageTrial.percent(server, STAGE), dev.rezus.vivacore.VivaConfig.knowledgeTrialPercent(STAGE)), false);
            }
        }
        return take;
    }

    /** ПКМ по терминалу: сдать все подходящие стержни из сумки. @return сколько сдано */
    static int handIn(ServerPlayer p) {
        Item it = item();
        if (it == null) return 0;
        Inventory inv = p.getInventory();
        int left = Math.min(inv.countItem(it), need() - have(p.server));
        if (left <= 0) {
            p.sendSystemMessage(Component.translatable(have(p.server) >= need() ? "vivacore.rods.full" : "vivacore.rods.status", have(p.server), need()));
            return 0;
        }
        int total = left;
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(it)) continue;
            int t = Math.min(left, s.getCount());
            s.shrink(t);
            left -= t;
        }
        p.playNotifySound(SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 0.4f, 1.4f);
        return give(p.server, total, p);
    }

    /** Стержни собраны и порог знаний стадии 3 пройден — открыть стадию 4. Зовётся при сдаче и после каждого знания. */
    public static boolean advanceIfReady(MinecraftServer server) {
        if (!open(server) || have(server) < need() || !StageTrial.isReady(server, STAGE)) return false;
        ServerStage.set(server, STAGE + 1);
        server.getPlayerList().broadcastSystemMessage(Component.translatable("vivacore.rods.opened", Stages.title(STAGE + 1)), false);
        VivaCore.LOGGER.info("Viva Core: испытание стержней пройдено, открыта стадия {}", STAGE + 1);
        return true;
    }

    /** Только для команд и тестов. */
    public static void set(MinecraftServer server, int count) {
        Data d = Data.get(server);
        d.count = Math.max(0, count);
        d.setDirty();
    }

    static final class Data extends SavedData {
        private static final SavedData.Factory<Data> FACTORY = new SavedData.Factory<>(Data::new, Data::load, null);
        int count;

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "vivacore_rod_trial");
        }

        static Data load(CompoundTag tag, HolderLookup.Provider r) {
            Data d = new Data();
            d.count = tag.getInt("count");
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider r) {
            tag.putInt("count", count);
            return tag;
        }
    }
}
