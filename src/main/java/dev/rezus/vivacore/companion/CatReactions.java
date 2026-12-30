package dev.rezus.vivacore.companion;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.army.Factions;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.compat.BoryaBridge;
import dev.rezus.vivacore.events.EventKind;
import dev.rezus.vivacore.events.EventLogic;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.Structures;
import dev.rezus.vivacore.zhiva.Zhiva;
import dev.rezus.vivacore.zhiva.ZhivaData;
import dev.rezus.vivacore.zhiva.ZhivaState;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Свой кот игрока (мод «Кот-компаньон», форк сборки) реагирует на сюжет Viva Core: открытие стадии, изученное знание,
 * имплант Живы и правду о нём, машины ORION, заражённых и Spore рядом, заражение игрока, ивенты задачи 14 (задача 15).
 * <p>
 * Стадия, Жива, машины и заражение — сравнением с прошлой проверкой раз в {@code companion.reactionCheckTicks}; первая
 * проверка после входа только запоминает состояние. Знание и ивенты зовут {@link #learned} и {@link #eventStarted} /
 * {@link #eventEnded} из своих мест. Тексты — lang {@code vivacore.companion.react.*}; без мода или со старым jar
 * кота ничего не происходит.
 */
public final class CatReactions {
    private CatReactions() {}

    /** Варианты реплик в lang: {@code vivacore.companion.react.<ключ>.1..N}. */
    public static final Map<String, Integer> LINES = Map.ofEntries(
            Map.entry("stage.2", 2), Map.entry("stage.3", 2), Map.entry("stage.4", 2), Map.entry("stage.5", 2),
            Map.entry("learned", 4),
            Map.entry("zhiva.couch", 2), Map.entry("zhiva.removed", 2), Map.entry("zhiva.revealed", 3),
            Map.entry("orion", 4), Map.entry("infected_machine", 3), Map.entry("spore", 3), Map.entry("infected", 3),
            Map.entry("event.zombie", 3), Map.entry("event.raid", 2), Map.entry("event.boss", 3),
            Map.entry("event.bloodmoon", 2), Map.entry("event.spring", 2),
            Map.entry("event.nuke", 2), Map.entry("event.defence", 2), Map.entry("event.outbreak", 2), Map.entry("event.noticed", 2), Map.entry("event.meteor", 2),
            Map.entry("event.fullmoon", 2), Map.entry("event.weather", 2), Map.entry("event.marauders", 2),
            Map.entry("event.newyear", 2), Map.entry("newyear.midnight", 2), // «Новый снег» — агент деревни
            Map.entry("village.lead", 3), Map.entry("village.arrive", 3), Map.entry("village.elder", 3),
            Map.entry("orion_cancelled", 2), Map.entry("nexus_destroyed", 2), Map.entry("finale", 2),
            Map.entry("space.leave", 3), Map.entry("space.back", 3), Map.entry("aether.back", 2), Map.entry("project.phase", 4), Map.entry("project.start", 2),
            Map.entry("event.won", 3), Map.entry("event.over", 2));

    /** Что было при прошлой проверке у игрока. */
    record Snapshot(ZhivaState zhiva, boolean foreignImplant, boolean orion, boolean infectedMachine, boolean spore,
                    boolean infected) {}

    private static final Map<UUID, Snapshot> LAST = new HashMap<>();
    private static final Map<UUID, Long> SPOKE = new HashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();
    private static int lastStage;
    /** Программа ОРИОНа отменена; Нексус уничтожен — при прошлой проверке; null — ещё не смотрели. */
    private static Boolean lastCancelled, lastNexus, lastSaved;
    private static Boolean present;

    static boolean enabled() {
        if (present == null) present = ModList.get().isLoaded(BoryaBridge.MOD_ID);
        return present && VivaConfig.catReactionsEnabled();
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (!enabled()) return;
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % VivaConfig.catReactionCheckTicks() != 0) return;
        int stage = ServerStage.get(server);
        boolean stageUp = lastStage != 0 && stage > lastStage;
        lastStage = stage;
        boolean cancelled = Orion.isProgramCancelled(server), nexus = Structures.nexusDestroyed(server);
        boolean silence = cancelled && Boolean.FALSE.equals(lastCancelled), clean = nexus && Boolean.FALSE.equals(lastNexus);
        lastCancelled = cancelled;
        lastNexus = nexus;
        boolean saved = dev.rezus.vivacore.zones.Nexus.saved(server), home = saved && Boolean.FALSE.equals(lastSaved);
        lastSaved = saved;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (stageUp) react(p, "stage." + stage, true);
            // Земля спасена — кот говорит сразу о доме, а не о последнем шаге
            if (home) react(p, "finale", true);
            else if (silence) react(p, "orion_cancelled", true);
            else if (clean) react(p, "nexus_destroyed", true);
            Snapshot now = snapshot(p);
            Snapshot was = LAST.put(p.getUUID(), now);
            if (was != null) compare(p, was, now);
        }
    }

    static Snapshot snapshot(ServerPlayer p) {
        ZhivaData z = Zhiva.data(p);
        boolean orion = false, infectedMachine = false, spore = false;
        double r = VivaConfig.catReactionRadius();
        for (Entity e : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(r), Entity::isAlive)) {
            if (Factions.isOrion(e)) orion = true;
            else if (Factions.isInfected(e)) infectedMachine = true;
            else if (Factions.isSporeMob(e)) spore = true;
        }
        boolean infected = false;
        List<? extends String> effects = VivaConfig.catInfectionEffects();
        for (MobEffectInstance effect : p.getActiveEffects()) {
            var id = BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value());
            if (id != null && (effects.contains(id.toString()) || effects.contains(id.getNamespace() + ":*"))) infected = true;
        }
        return new Snapshot(z.state(), z.foreignImplant(), orion, infectedMachine, spore, infected);
    }

    /** Что изменилось с прошлой проверки — о том и говорит (Жива — без паузы). */
    static void compare(ServerPlayer p, Snapshot was, Snapshot now) {
        for (String key : changes(was, now)) react(p, key, key.startsWith("zhiva."));
    }

    /** Ключи реплик по разнице двух проверок, по порядку важности. Заражённая машина важнее обычной. */
    static List<String> changes(Snapshot was, Snapshot now) {
        List<String> keys = new java.util.ArrayList<>();
        if (now.foreignImplant && !was.foreignImplant) keys.add("zhiva.couch");
        if (now.zhiva != was.zhiva && now.zhiva == ZhivaState.REMOVED) keys.add("zhiva.removed");
        if (now.zhiva != was.zhiva && now.zhiva == ZhivaState.REVEALED) keys.add("zhiva.revealed");
        if (now.infected && !was.infected) keys.add("infected");
        if (now.infectedMachine && !was.infectedMachine) keys.add("infected_machine");
        else if (now.orion && !was.orion) keys.add("orion");
        if (now.spore && !was.spore) keys.add("spore");
        return keys;
    }

    /** Знание изучено (зовёт {@code Learning.learn}): говорит не всегда, чтобы не болтать на каждый рецепт. */
    public static void learned(ServerPlayer p, Knowledge k) {
        if (!enabled() || RANDOM.nextDouble() >= VivaConfig.catLearnChance()) return;
        react(p, "learned", false, k.link());
    }

    /** Ивент начался: коты всех игроков. */
    public static void eventStarted(MinecraftServer server, EventKind kind) {
        if (!enabled()) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) react(p, "event." + kind.id, true);
    }

    /** Ивент закончился: победа или просто конец. */
    public static void eventEnded(MinecraftServer server, EventLogic.End reason) {
        if (!enabled()) return;
        String key = reason == EventLogic.End.WON ? "event.won" : "event.over";
        for (ServerPlayer p : server.getPlayerList().getPlayers()) react(p, key, true);
    }

    /** «Пусковой комплекс»: фаза закончена или пуск (задача 23, п. 6). */
    public static void project(ServerPlayer p, String key) {
        if (enabled()) react(p, key.equals("start") ? "project.start" : "project.phase", true);
    }

    /** «Новый снег»: полночь, салют (агент деревни). */
    public static void newYearMidnight(ServerPlayer p) {
        if (enabled()) react(p, "newyear.midnight", true);
    }

    /** Хозяин улетает с Земли: ракета начала отсчёт. */
    public static void leave(ServerPlayer p) {
        if (enabled()) react(p, "space.leave", true);
    }

    /** Хозяин вернулся с планеты: своя реплика про неё, если есть. true — кот рядом и сказал. */
    public static boolean home(ServerPlayer p, String planet) {
        return enabled() && react(p, LINES.containsKey(planet + ".back") ? planet + ".back" : "space.back", true);
    }

    /** Деревня (задача 24): lead — повёл, arrive — дошли, elder — первый разговор со старостой. */
    public static void village(ServerPlayer p, String key) {
        if (enabled()) react(p, "village." + key, true);
    }

    /** Реплика кота: не чаще {@code companion.reactionCooldownSeconds}, кроме force. true — кот сказал. */
    static boolean react(ServerPlayer p, String key, boolean force, Object... args) {
        Integer lines = LINES.get(key);
        if (lines == null) return false;
        long now = p.server.getTickCount();
        Long last = SPOKE.get(p.getUUID());
        if (!force && last != null && now - last < VivaConfig.catReactionCooldownSeconds() * 20L) return false;
        Component line = Component.translatable("vivacore.companion.react." + key + "." + (1 + RANDOM.nextInt(lines)), args);
        if (!BoryaBridge.say(p, line)) return false;
        SPOKE.put(p.getUUID(), now);
        return true;
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        LAST.clear();
        SPOKE.clear();
        lastStage = 0;
        lastCancelled = lastNexus = lastSaved = null;
    }
}
