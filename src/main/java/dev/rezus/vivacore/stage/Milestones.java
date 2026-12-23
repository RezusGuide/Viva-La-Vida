package dev.rezus.vivacore.stage;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.builder.Builder;
import dev.rezus.vivacore.events.EventRewards;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeManager;
import dev.rezus.vivacore.orders.Orders;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.project.Project;
import dev.rezus.vivacore.project.RodTrial;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
import dev.rezus.vivacore.village.Growth;
import dev.rezus.vivacore.village.Land;
import dev.rezus.vivacore.village.Village;
import dev.rezus.vivacore.village.npc.Newcomers;
import dev.rezus.vivacore.zhiva.ZhivaStory;
import dev.rezus.vivacore.zones.Nexus;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Вехи сюжета для квестов FTB и метки мест (23.12): квест сам видит, что шаг сделан, — по скрытому достижению
 * {@code vivacore:story/<веха>}. Общие вехи (стадии, ОРИОН, Нексус) получает каждый, кто в сети или войдёт позже.
 * Номера в «09 Тесты» нет — StoryGameTests.
 */
public final class Milestones {
    private Milestones() {}

    private static final int EVERY = 100, ARRIVED = 200;
    private static final String CRITERION = "done", MARKED = "sites.marked";

    static final Map<String, Predicate<ServerPlayer>> ALL = new LinkedHashMap<>();

    static {
        ALL.put("elder", p -> Village.met(p));
        ALL.put("bed", p -> p.getRespawnPosition() != null);
        ALL.put("order", p -> Orders.total(p) > 0);
        ALL.put("home", p -> HomeData.get(p.server).homeOf(p.getUUID()).filter(HomeData.Home::approved).isPresent());
        ALL.put("cottage", p -> Growth.accepted(p.server, Land.Kind.HOUSE));
        ALL.put("neighbour", p -> Newcomers.any(p.server));
        for (int n = ServerStage.MIN + 1; n <= ServerStage.MAX; n++) {
            int stage = n;
            ALL.put("stage_" + n, p -> ServerStage.get(p.server) >= stage);
        }
        ALL.put("iron", p -> knows(p, "iron_tools"));
        ALL.put("nether", p -> p.level().dimension() == Level.NETHER);
        ALL.put("building", p -> Growth.accepted(p.server, Land.Kind.BUILDING));
        ALL.put("night", EventRewards::earned);
        ALL.put("cogs", p -> knows(p, "shafts_and_cogs"));
        ALL.put("press", p -> knows(p, "press_and_basin"));
        ALL.put("rod", p -> RodTrial.have(p.server) > 0);
        ALL.put("road", p -> Orion.isProgramCancelled(p.server) || near(p, SiteType.LAB) || near(p, SiteType.NEXUS));
        ALL.put("orion", p -> Orion.isProgramCancelled(p.server));
        ALL.put("nexus", p -> Structures.nexusDestroyed(p.server));
        ALL.put("earth", p -> Nexus.saved(p.server));
        ALL.put("launch", p -> Project.launched(p.server));
    }

    private static boolean knows(ServerPlayer p, String knowledge) {
        Knowledge k = KnowledgeManager.index(p.server).get(knowledge);
        return k != null && KnowledgeManager.knows(p.getUUID(), k);
    }

    /** Добрался до лаборатории или Третьего трюма: их уже видно. Раньше стадии меток не считается. */
    private static boolean near(ServerPlayer p, SiteType type) {
        BlockPos at = site(p.server, type);
        return at != null && p.level().dimension() == Level.OVERWORLD && Math.hypot(at.getX() - p.getX(), at.getZ() - p.getZ()) < ARRIVED;
    }

    public static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "story/" + name);
    }

    public static void onServerTick(ServerTickEvent.Post e) {
        if (e.getServer().getTickCount() % EVERY != 47) return;
        for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) if (!Builder.is(p)) check(p);
    }

    public static void check(ServerPlayer p) {
        ALL.forEach((name, done) -> {
            AdvancementHolder a = p.server.getAdvancements().get(id(name));
            if (a != null && !p.getAdvancements().getOrStartProgress(a).isDone() && done.test(p)) p.getAdvancements().award(a, CRITERION);
        });
        BlockPos lab = site(p.server, SiteType.LAB), hold = site(p.server, SiteType.NEXUS);
        if (lab == null && hold == null || !ZhivaStory.first(p, MARKED)) return;
        // зачем туда идти: сделанное другими уже не зовёт
        boolean machines = lab != null && !Orion.isProgramCancelled(p.server);
        if (!machines && hold == null) return;
        p.sendSystemMessage(Component.translatable("vivacore.sites.marked"));
        if (machines) p.sendSystemMessage(Component.translatable("vivacore.sites.marked.lab", lab.getX(), lab.getZ()));
        if (hold != null) p.sendSystemMessage(Component.translatable("vivacore.sites.marked.hold", hold.getX(), hold.getZ()));
        p.sendSystemMessage(Component.translatable("vivacore.sites.marked.far", far(p.server, machines ? lab : hold)));
    }

    /** Сколько блоков от спавна, до тысяч: дорога из деревни, а не от того места, где игрок сейчас. */
    static int far(MinecraftServer server, BlockPos to) {
        BlockPos spawn = server.overworld().getSharedSpawnPos();
        return (int) Math.round(Math.hypot(to.getX() - spawn.getX(), to.getZ() - spawn.getZ()) / 1000) * 1000;
    }

    /**
     * Где лаборатория или Третий трюм — для Летописи. Отсек отдаёт точки падения, когда получил питание (стадия финала Земли):
     * до них десятки тысяч блоков, без метки их не найти. null — ещё рано, места нет или Нексуса больше нет.
     */
    @Nullable
    public static BlockPos site(MinecraftServer server, SiteType type) {
        if (ServerStage.get(server) < Math.max(ServerStage.UNDERSTANDING, VivaConfig.orionFinaleStage())) return null;
        if (type == SiteType.NEXUS && Structures.nexusDestroyed(server)) return null;
        return Structures.position(server, type);
    }

    /** Метка для Летописи этого игрока; строителю не нужна. */
    @Nullable
    public static BlockPos mark(ServerPlayer p, SiteType type) {
        return Builder.is(p) ? null : site(p.server, type);
    }
}
