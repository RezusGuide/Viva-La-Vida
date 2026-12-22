package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.compat.AStagesBridge;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Шесть способов изучения (заметка «07 Книга знаний»). Любой работает, только если стадия знания открыта на сервере.
 * Всё считается на сервере.
 */
public final class Learning {
    private Learning() {}

    public enum Result { LEARNED, ALREADY, STAGE_CLOSED }

    /** Сколько тиков подряд игрок смотрит на то, что открывает знание. */
    private static final Map<UUID, Map<Knowledge, Integer>> LOOK = new HashMap<>();
    private static int lastStage = -1;

    private static boolean learns(ServerPlayer p) {
        return VivaConfig.knowledgeEnabled() && !(p instanceof FakePlayer) && !p.isSpectator();
    }

    /** Изучить по-честному: стадия должна быть открыта. Пишет в чат. */
    public static Result learn(ServerPlayer p, Knowledge k) {
        if (KnowledgeManager.knows(p.getUUID(), k)) return Result.ALREADY;
        if (k.stage() > ServerStage.get(p.server)) return Result.STAGE_CLOSED;
        AStagesBridge.addPlayerStages(p.getUUID(), Set.of(k.stageKey()));
        p.sendSystemMessage(Component.translatable("vivacore.knowledge.learned", k.link()));
        dev.rezus.vivacore.companion.CatReactions.learned(p, k);
        dev.rezus.vivacore.zhiva.ZhivaCloseness.onLearned(p, k.kind());
        dev.rezus.vivacore.compat.CyberCapacity.sync(p);
        // стадия сменилась — пороги посчитает tickServer
        if (!StageTrial.advanceIfReady(p.server)) dev.rezus.vivacore.events.StoryEvents.onKnowledge(p.server);
        return Result.LEARNED;
    }

    private static void learnAll(ServerPlayer p, List<Knowledge> list) {
        for (Knowledge k : list) learn(p, k);
    }

    // --- 1 и 2: ингредиенты, находка ---

    /** Предмет оказался у игрока: запомнить, проверить рецепты и находку. */
    public static void onItemSeen(ServerPlayer p, Item item) {
        if (!learns(p)) return;
        learnAll(p, KnowledgeManager.index(p.server).byPickup(item));
        KnowledgeProgress progress = p.getData(VivaRegistries.KNOWLEDGE_PROGRESS);
        if (!progress.add(item)) return;
        KnowledgeRecipes recipes = KnowledgeManager.recipes(p.server);
        for (Knowledge k : recipes.byIngredient(item)) {
            if (recipes.progress(k, progress::has).complete()) learn(p, k);
        }
    }

    public static void onBlockMined(ServerPlayer p, Block block) {
        if (learns(p)) learnAll(p, KnowledgeManager.index(p.server).byPickup(block));
    }

    /** Весь инвентарь: предметы из сундуков, от игроков, из команд. */
    public static void scanInventory(ServerPlayer p) {
        if (!learns(p)) return;
        Set<Item> items = new LinkedHashSet<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!s.isEmpty()) items.add(s.getItem());
        }
        for (Item i : items) onItemSeen(p, i);
    }

    /** Ингредиенты могли быть собраны, пока стадия была закрыта или пока знания не было в датапаке. */
    public static void recheck(ServerPlayer p) {
        if (!learns(p)) return;
        KnowledgeRecipes recipes = KnowledgeManager.recipes(p.server);
        KnowledgeProgress progress = p.getData(VivaRegistries.KNOWLEDGE_PROGRESS);
        for (Knowledge k : KnowledgeManager.index(p.server).all()) {
            if (k.hasRule(LearnRule.Type.INGREDIENTS) && recipes.progress(k, progress::has).complete()) learn(p, k);
        }
    }

    /** «Найдено X из Y» — для команды info и планшета. */
    static KnowledgeRecipes.Progress progress(ServerPlayer p, Knowledge k) {
        return KnowledgeManager.recipes(p.server).progress(k, p.getData(VivaRegistries.KNOWLEDGE_PROGRESS)::has);
    }

    // --- 3 и 4: взгляд ---

    /** Вызывать раз в ticks тиков. Знание открывается, когда взгляд держится knowledge.lookTicks без перерыва. */
    public static void look(ServerPlayer p, int ticks) {
        if (!learns(p)) {
            LOOK.remove(p.getUUID());
            return;
        }
        Map<Knowledge, Integer> before = LOOK.getOrDefault(p.getUUID(), Map.of());
        Map<Knowledge, Integer> now = new HashMap<>();
        int stage = ServerStage.get(p.server);
        for (Knowledge k : inSight(p)) {
            if (k.stage() > stage || KnowledgeManager.knows(p.getUUID(), k)) continue;
            int t = before.getOrDefault(k, 0) + ticks;
            if (t >= VivaConfig.knowledgeLookTicks()) learn(p, k);
            else now.put(k, t);
        }
        if (now.isEmpty()) LOOK.remove(p.getUUID());
        else LOOK.put(p.getUUID(), now);
    }

    private static Collection<Knowledge> inSight(ServerPlayer p) {
        KnowledgeIndex index = KnowledgeManager.index(p.server);
        double blockRange = VivaConfig.knowledgeLookBlockRange(), entityRange = VivaConfig.knowledgeLookEntityRange();
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1f);
        // луч упирается в первый блок: сквозь стены не видно
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(dir.scale(Math.max(blockRange, entityRange))),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        double wall = hit.getType() == HitResult.Type.MISS ? Double.MAX_VALUE : hit.getLocation().distanceTo(eye);

        double reach = Math.min(entityRange, wall);
        Vec3 end = eye.add(dir.scale(reach));
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(p, eye, end,
                new AABB(eye, end).inflate(1), e -> !e.isSpectator() && e.isPickable() && !e.isInvisible(), reach * reach);
        if (entity != null) {
            return shownBy(index, entity.getEntity());
        }
        if (wall > blockRange) return List.of();
        return index.byLook(p.level().getBlockState(hit.getBlockPos()).getBlock());
    }

    /** Что можно узнать, глядя на сущность: она сама, а у игрока — предметы в руках и надетые. */
    static Set<Knowledge> shownBy(KnowledgeIndex index, Entity e) {
        Set<Knowledge> out = new LinkedHashSet<>(index.byLook(e.getType()));
        if (e instanceof Player other) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack s = other.getItemBySlot(slot);
                if (!s.isEmpty()) out.addAll(index.byLookPlayer(s.getItem()));
            }
        }
        return out;
    }

    // --- тики ---

    public static void tick(ServerPlayer p) {
        int t = p.tickCount + p.getId(); // игроки — в разные тики
        if (t % VivaConfig.knowledgeInventoryInterval() == 0) scanInventory(p);
        int every = VivaConfig.knowledgeLookInterval();
        if (t % every == 0) look(p, every);
    }

    /** Стадия сервера сменилась (командой Viva Core, AStages или квестом) — проверить накопленное у всех. */
    public static void tickServer(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        int stage = ServerStage.get(server);
        if (stage == lastStage) return;
        lastStage = stage;
        dev.rezus.vivacore.events.StoryEvents.onKnowledge(server);
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) recheck(p);
    }

    public static void forget(UUID player) {
        LOOK.remove(player);
    }

    public static void reset() {
        LOOK.clear();
        lastStage = -1;
    }
}
