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

    /** QUEUED — заработано и встало в очередь цепочки, WAITING — уже стояло в ней. */
    public enum Result { LEARNED, ALREADY, STAGE_CLOSED, QUEUED, WAITING }

    /** Сколько тиков подряд игрок смотрит на то, что открывает знание. */
    private static final Map<UUID, Map<Knowledge, Integer>> LOOK = new HashMap<>();
    /** Когда игрок получил последнее умение, тик сервера: от него считается задержка цепочки. */
    private static final Map<UUID, Long> LAST = new HashMap<>();
    /** Что изучено с прошлого тика игрока: в чат — одной строкой. */
    private static final Map<UUID, List<Knowledge>> CHAT = new HashMap<>();
    private static int lastStage = -1;

    private static boolean learns(ServerPlayer p) {
        return VivaConfig.knowledgeEnabled() && !(p instanceof FakePlayer) && !p.isSpectator() && !dev.rezus.vivacore.builder.Builder.is(p);
    }

    /**
     * Изучить по-честному: стадия должна быть открыта, цепочка — пройдена. Знание с {@code requires} идёт через очередь
     * игрока: собранное не теряется, приходит само. Пишет в чат.
     */
    public static Result learn(ServerPlayer p, Knowledge k) {
        if (KnowledgeManager.knows(p.getUUID(), k)) return Result.ALREADY;
        if (k.stage() > ServerStage.get(p.server)) return Result.STAGE_CLOSED;
        if (!k.requires().isEmpty()) {
            if (!p.getData(VivaRegistries.KNOWLEDGE_QUEUE).add(k.id())) return Result.WAITING;
            return release(p, p.server.getTickCount()) == k ? Result.LEARNED : Result.QUEUED;
        }
        give(p, k, p.server.getTickCount());
        return Result.LEARNED;
    }

    /**
     * Показали (23.12, Батыр: староста дарит кровать и показывает, как на ней спать): стадия — как обычно, цепочку {@code requires}
     * не ждёт. Только для одного знания: всё остальное, верстак тоже, игрок открывает сам.
     */
    public static Result shown(ServerPlayer p, Knowledge k) {
        if (KnowledgeManager.knows(p.getUUID(), k)) return Result.ALREADY;
        if (k.stage() > ServerStage.get(p.server)) return Result.STAGE_CLOSED;
        p.getData(VivaRegistries.KNOWLEDGE_QUEUE).remove(k.id());
        give(p, k, p.server.getTickCount());
        return Result.LEARNED;
    }

    /** Всё, что должно быть изучено раньше, изучено. Знания, которых нет в сборке, не ждём. */
    public static boolean chainOpen(ServerPlayer p, Knowledge k) {
        KnowledgeIndex index = KnowledgeManager.index(p.server);
        for (String id : k.requires()) {
            Knowledge r = index.get(id);
            if (r != null && !KnowledgeManager.knows(p.getUUID(), r)) return false;
        }
        return true;
    }

    /** Отдать одно знание из очереди, если прошла задержка. @return что пришло или null */
    @javax.annotation.Nullable
    static Knowledge release(ServerPlayer p, long now) {
        KnowledgeQueue queue = p.getData(VivaRegistries.KNOWLEDGE_QUEUE);
        if (queue.isEmpty()) return null;
        Long last = LAST.get(p.getUUID());
        if (last != null && now - last < VivaConfig.knowledgeChainDelaySeconds() * 20L) return null;
        KnowledgeIndex index = KnowledgeManager.index(p.server);
        int stage = ServerStage.get(p.server);
        for (String id : queue.ids()) {
            Knowledge k = index.get(id);
            if (k == null) continue; // мод временно убран — подождёт
            if (KnowledgeManager.knows(p.getUUID(), k)) { // выдали командой
                queue.remove(id);
            } else if (k.stage() <= stage && chainOpen(p, k)) {
                queue.remove(id);
                give(p, k, now);
                return k;
            }
        }
        return null;
    }

    private static void give(ServerPlayer p, Knowledge k, long now) {
        if (k.skill()) LAST.put(p.getUUID(), now); // встречи и подвиги цепочку не задерживают
        AStagesBridge.addPlayerStages(p.getUUID(), Set.of(k.stageKey()));
        if (k.kind() == Knowledge.Kind.FEAT) { // подвиг — новость для всех (Батыр 22.12)
            p.server.getPlayerList().broadcastSystemMessage(Component.translatable("vivacore.knowledge.feat.done", p.getDisplayName(), k.link()), false);
        } else {
            CHAT.computeIfAbsent(p.getUUID(), x -> new ArrayList<>()).add(k);
        }
        dev.rezus.vivacore.companion.CatReactions.learned(p, k);
        dev.rezus.vivacore.zhiva.ZhivaCloseness.onLearned(p, k.kind());
        dev.rezus.vivacore.compat.CyberCapacity.sync(p);
        // стадия сменилась — пороги посчитает tickServer
        if (!StageTrial.advanceIfReady(p.server)) dev.rezus.vivacore.events.StoryEvents.onKnowledge(p.server);
    }

    /** Изученное за тик — одной строкой: до трёх названий, больше — два и «ещё N». */
    static void flushChat(ServerPlayer p) {
        List<Knowledge> list = CHAT.remove(p.getUUID());
        if (list != null) p.sendSystemMessage(chatLine(list));
    }

    static Component chatLine(List<Knowledge> list) {
        List<Knowledge> shown = list.size() <= 3 ? list : list.subList(0, 2);
        Component names = net.minecraft.network.chat.ComponentUtils.formatList(shown, Component.literal(", "), Knowledge::link);
        return shown.size() == list.size() ? Component.translatable("vivacore.knowledge.learned", names)
                : Component.translatable("vivacore.knowledge.learned_more", names, list.size() - shown.size());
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
        if (t % 20 == 0 && learns(p)) {
            release(p, p.server.getTickCount());
            Feats.tick(p, t);
        }
        flushChat(p);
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
        LAST.remove(player);
        CHAT.remove(player);
    }

    public static void reset() {
        LOOK.clear();
        LAST.clear();
        CHAT.clear();
        lastStage = -1;
    }
}
