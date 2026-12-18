package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.shield.Shields;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Разбойник «Нападения землян» грабит: нет цели для атаки — идёт к ближайшему непустому хранилищу вне щита
 * (тег {@code vivacore:marauder_loot}: сундуки, бочки, шалкеры), две секунды роется и уносит несколько стопок. Несёт в
 * данных сущности, поэтому награбленное переживает перезагрузку чанка и падает с убитого ({@link #onDrops}).
 * Сундуки с неоткрытой добычей (таблица лута) не трогает. Номера в «09 Тесты» нет — MarauderGameTests.
 */
public final class MarauderLootGoal extends Goal {
    static final TagKey<Block> LOOT = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "marauder_loot"));
    private static final String BAG = "vivacore_loot";
    private static final int RUMMAGE = 40, GIVE_UP = 400, HEIGHT = 8;

    private final Raider mob;
    private final int event;
    /** Куда не дошёл или где уже был: до какого игрового тика туда не ходить. */
    private final Map<BlockPos, Long> skip = new HashMap<>();
    @Nullable
    private BlockPos chest;
    private int work, walk;

    private MarauderLootGoal(Raider mob, int event) {
        this.mob = mob;
        this.event = event;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Дать цель, если её ещё нет (после загрузки чанка цели моба собираются заново). Важнее похода к центру рейда (3). */
    static void give(Raider mob, int event) {
        if (mob.goalSelector.getAvailableGoals().stream().noneMatch(g -> g.getGoal() instanceof MarauderLootGoal)) {
            mob.goalSelector.addGoal(2, new MarauderLootGoal(mob, event));
        }
    }

    @Override
    public boolean canUse() {
        if (mob.getTarget() != null || !(mob.level() instanceof ServerLevel level) || mob.getRandom().nextInt(10) != 0) return false;
        if (bag(mob).size() >= VivaConfig.marauderCarryStacks()) return false;
        chest = find(level, mob.blockPosition(), VivaConfig.marauderLootRadius(), skip);
        return chest != null;
    }

    @Override
    public boolean canContinueToUse() {
        return chest != null && mob.getTarget() == null;
    }

    @Override
    public void start() {
        work = walk = 0;
    }

    @Override
    public void stop() {
        chest = null;
        mob.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (chest == null) return; // через тик игра вызывает tick() без canContinueToUse
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 at = Vec3.atCenterOf(chest);
        mob.getLookControl().setLookAt(at);
        if (mob.distanceToSqr(at) > 6.5) {
            if (walk++ % 20 == 0) mob.getNavigation().moveTo(at.x, at.y, at.z, 1.1);
            if (walk > GIVE_UP || walk > 60 && mob.getNavigation().isDone()) skip(level); // дороги нет
            return;
        }
        mob.getNavigation().stop();
        if (work++ % 10 == 0) mob.swing(InteractionHand.MAIN_HAND);
        if (work < RUMMAGE) return;
        int n = steal(level, chest, mob);
        if (n > 0) MarauderEvent.stolen(level.getServer(), event, n);
        skip(level);
    }

    private void skip(ServerLevel level) {
        skip.put(chest, level.getGameTime() + 1200);
        chest = null;
    }

    @Override
    public String toString() { // для GameTest
        return "сундук " + chest + ", шёл " + walk + ", рылся " + work + ", пропуск " + skip;
    }

    /** Ближайшее хранилище, которое можно грабить. */
    @Nullable
    static BlockPos find(ServerLevel level, BlockPos from, int radius, Map<BlockPos, Long> skip) {
        BlockPos best = null;
        double bestDist = (double) radius * radius;
        for (int cx = (from.getX() - radius) >> 4; cx <= (from.getX() + radius) >> 4; cx++) {
            for (int cz = (from.getZ() - radius) >> 4; cz <= (from.getZ() + radius) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockPos p : chunk.getBlockEntities().keySet()) {
                    double d = p.distSqr(from);
                    if (d >= bestDist || Math.abs(p.getY() - from.getY()) > HEIGHT || skip.getOrDefault(p, 0L) > level.getGameTime()) continue;
                    if (!lootable(level, p)) continue;
                    best = p.immutable();
                    bestDist = d;
                }
            }
        }
        return best;
    }

    /** Хранилище вне щита, с вещами и без неоткрытой таблицы добычи. */
    static boolean lootable(ServerLevel level, BlockPos p) {
        if (!level.getBlockState(p).is(LOOT) || Shields.covers(level, p)) return false;
        BlockEntity be = level.getBlockEntity(p);
        if (be == null || be instanceof RandomizableContainerBlockEntity r && r.getLootTable() != null) return false;
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
        if (items == null) return false;
        for (int i = 0; i < items.getSlots(); i++) if (!items.getStackInSlot(i).isEmpty()) return true;
        return false;
    }

    /** Забрать до marauderLootStacks стопок. @return сколько предметов */
    static int steal(ServerLevel level, BlockPos p, LivingEntity mob) {
        if (!lootable(level, p)) return 0;
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
        ListTag bag = bag(mob);
        int left = Math.min(VivaConfig.marauderLootStacks(), VivaConfig.marauderCarryStacks() - bag.size()), n = 0;
        for (int i = 0; i < items.getSlots() && left > 0; i++) {
            ItemStack got = items.extractItem(i, items.getStackInSlot(i).getCount(), false);
            if (got.isEmpty()) continue;
            n += got.getCount();
            left--;
            bag.add(got.save(level.registryAccess()));
        }
        if (n == 0) return 0;
        mob.getPersistentData().put(BAG, bag);
        level.playSound(null, p, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 1f, 0.8f);
        for (ServerPlayer near : level.players()) {
            if (near.distanceToSqr(Vec3.atCenterOf(p)) < 64 * 64) {
                near.displayClientMessage(Component.translatable("vivacore.event.marauders.stole", p.getX(), p.getY(), p.getZ()), true);
            }
        }
        return n;
    }

    private static ListTag bag(LivingEntity mob) {
        return mob.getPersistentData().getList(BAG, Tag.TAG_COMPOUND);
    }

    /** Убитый мародёр роняет награбленное. */
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity mob = event.getEntity();
        if (!(mob.level() instanceof ServerLevel level) || !mob.getPersistentData().contains(BAG)) return;
        for (Tag t : bag(mob)) {
            ItemStack.parse(level.registryAccess(), t).ifPresent(s -> {
                ItemEntity item = new ItemEntity(level, mob.getX(), mob.getY() + 0.5, mob.getZ(), s);
                item.setUnlimitedLifetime();
                event.getDrops().add(item);
            });
        }
        mob.getPersistentData().remove(BAG);
    }
}
