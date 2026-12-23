package dev.rezus.vivacore.stage;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.builder.Builder;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.orders.Orders;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.project.Project;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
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
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Вехи сюжета для квестов FTB и метки мест (23.12): квест сам видит, что шаг сделан, — по скрытому достижению
 * {@code vivacore:story/<веха>}. Общие вехи (стадии, ОРИОН, Нексус) получает каждый, кто в сети или войдёт позже.
 * Номера в «09 Тесты» нет — StoryGameTests.
 */
public final class Milestones {
    private Milestones() {}

    private static final int EVERY = 100;
    private static final String CRITERION = "done", MARKED = "sites.marked";

    static final Map<String, Predicate<ServerPlayer>> ALL = new LinkedHashMap<>();

    static {
        ALL.put("elder", p -> Village.met(p));
        ALL.put("order", p -> Orders.total(p) > 0);
        ALL.put("home", p -> HomeData.get(p.server).homeOf(p.getUUID()).filter(HomeData.Home::approved).isPresent());
        ALL.put("neighbour", p -> Newcomers.any(p.server));
        for (int n = ServerStage.MIN + 1; n <= ServerStage.MAX; n++) {
            int stage = n;
            ALL.put("stage_" + n, p -> ServerStage.get(p.server) >= stage);
        }
        ALL.put("orion", p -> Orion.isProgramCancelled(p.server));
        ALL.put("nexus", p -> Structures.nexusDestroyed(p.server));
        ALL.put("earth", p -> Nexus.saved(p.server));
        ALL.put("launch", p -> Project.launched(p.server));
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
        if (lab != null && hold != null && ZhivaStory.first(p, MARKED)) {
            p.sendSystemMessage(Component.translatable("vivacore.sites.marked", lab.getX(), lab.getZ(), hold.getX(), hold.getZ()));
        }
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
}
