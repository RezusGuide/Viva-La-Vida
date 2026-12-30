package dev.rezus.vivacore.orders;

import dev.rezus.vivacore.village.Reputation;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Доска принимает заводской заказ с воронки и конвейера: один всегда пустой слот, назад не отдаёт, лишнее и чужое остаётся в машине.
 * Вклад — тому, кто поставил машину с этой стороны доски; деревня хозяина не знает — в общий счёт ({@link FactoryOrders#close}).
 */
public record FactoryIntake(ServerLevel level, BlockPos pos, @Nullable Direction side) implements IItemHandler {
    public static void onCapabilities(RegisterCapabilitiesEvent e) {
        e.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) -> level instanceof ServerLevel s ? new FactoryIntake(s, pos.immutable(), side) : null,
                OrdersRegistry.BOARD.get());
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        int n = FactoryOrders.room(level.getServer(), stack);
        if (n <= 0) return stack;
        if (!simulate) {
            UUID who = side == null ? null : Reputation.placer(level, pos.relative(side));
            FactoryOrders.take(level.getServer(), n, who, who == null ? "" : name(who));
        }
        return stack.copyWithCount(stack.getCount() - n);
    }

    private String name(UUID who) {
        var cache = level.getServer().getProfileCache();
        return cache == null ? "?" : cache.get(who).map(com.mojang.authlib.GameProfile::getName).orElse("?");
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return FactoryOrders.room(level.getServer(), stack) > 0;
    }
}
