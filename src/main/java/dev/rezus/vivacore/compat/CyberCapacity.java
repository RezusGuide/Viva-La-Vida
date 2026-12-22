package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeManager;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Вместимость имплантов Chromeware от знаний и стадии (задача 19, п. 13; номера в «09 Тесты» нет; баланс —
 * {@code docs/chromeware-balance.md}, раздел «Вместимость от знаний»). Chromeware 1.4.3 считает
 * {@code limit = baseLimit + CAPACITY_BONUS + конечности + компрессор + навык} (×2 в чужом теле); baseLimit — attachment
 * CAPACITY_LIMIT, если стоит CAPACITY_CUSTOM_LIMIT, иначе конфиг starting_capacity. Viva Core ставит базу (свою, с
 * флагом) и бонус. Chromeware переписывает CAPACITY_BONUS при входе и достижениях Create — мы слушаем те же события с
 * самым низким приоритетом (после него) и ещё раз в {@code cyberCapacity.syncSeconds}.
 */
public final class CyberCapacity {
    private CyberCapacity() {}

    /** Сколько Chromeware даёт за одну задачу Create ({@code CapacityProgress.PER_ADVANCEMENT} в 1.4.3). */
    public static final int CHROMEWARE_PER_TASK = 5;

    public static void init(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, (PlayerEvent.PlayerLoggedInEvent e) -> sync(e.getEntity()));
        bus.addListener(EventPriority.LOWEST, (AdvancementEvent.AdvancementEarnEvent e) -> sync(e.getEntity()));
        bus.addListener(EventPriority.LOWEST, (AdvancementEvent.AdvancementProgressEvent e) -> sync(e.getEntity()));
        bus.addListener(CyberCapacity::onServerTick);
    }

    /** Знания игрока, в десятых долях вместимости: умение, встреча и подвиг весят по-разному. */
    public static int tenths(int skills, int encounters, int feats) {
        return skills * VivaConfig.cyberKnowledgeTenths() + encounters * VivaConfig.cyberEncounterTenths() + feats * VivaConfig.cyberFeatTenths();
    }

    /** База: старт + знания (в десятых, вниз) + бонус стадии. */
    public static int base(int tenths, int stage) {
        List<Integer> stages = VivaConfig.cyberStageBonus();
        int stageBonus = stages.isEmpty() ? 0 : stages.get(Math.max(0, Math.min(stages.size(), stage) - 1));
        return VivaConfig.cyberStart() + tenths / 10 + stageBonus;
    }

    /** Оставленная доля бонуса Chromeware за задачи Create. */
    public static int createBonus(int tasks) {
        return Math.max(0, tasks) * CHROMEWARE_PER_TASK * VivaConfig.cyberCreatePercent() / 100;
    }

    /** {@link #tenths(int, int, int)} того, что игрок знает. */
    public static int tenths(ServerPlayer p) {
        int[] n = new int[Knowledge.Kind.values().length];
        for (Knowledge k : KnowledgeManager.index(p.server).all()) if (KnowledgeManager.knows(p.getUUID(), k)) n[k.kind().ordinal()]++;
        return tenths(n[Knowledge.Kind.SKILL.ordinal()], n[Knowledge.Kind.ENCOUNTER.ordinal()], n[Knowledge.Kind.FEAT.ordinal()]);
    }

    /** Пересчитать игрока. @return изменилось ли у Chromeware */
    public static boolean sync(net.minecraft.world.entity.player.Player player) {
        if (!(player instanceof ServerPlayer p) || !VivaConfig.cyberEnabled() || !ChromewareCompat.isLoaded()) return false;
        int tasks = ChromewareCompat.createCapacityTasks(p);
        if (tasks < 0) return false;
        return ChromewareCompat.setCapacity(p, base(tenths(p), ServerStage.get(p.server)), createBonus(tasks));
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % (VivaConfig.cyberSyncSeconds() * 20) != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sync(p);
    }
}
