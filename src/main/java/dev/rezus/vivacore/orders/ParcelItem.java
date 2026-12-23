package dev.rezus.vivacore.orders;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** Посылка: ПКМ на месте — доставлена, по дороге — подскажет, сколько идти. Живёт, пока живёт заказ: обычная — день, дальняя — orders.longDays. */
public class ParcelItem extends Item {
    public ParcelItem(Properties p) {
        super(p);
    }

    static ItemStack of(Order o, int roll, BlockPos to) {
        ItemStack s = new ItemStack(OrdersRegistry.PARCEL.get());
        CompoundTag t = new CompoundTag();
        t.putString("order", o.id());
        t.putInt("roll", roll);
        t.putInt("x", to.getX());
        t.putInt("z", to.getZ());
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        return s;
    }

    static CompoundTag tag(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    static boolean isFor(ItemStack s, String order, int roll) {
        if (!s.is(OrdersRegistry.PARCEL.get())) return false;
        CompoundTag t = tag(s);
        return t.getString("order").equals(order) && t.getInt("roll") == roll;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p) Orders.deliver(p, stack);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        CompoundTag t = tag(stack);
        if (t.contains("x")) lines.add(Component.translatable("item.vivacore.parcel.to", t.getInt("x"), t.getInt("z")).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.vivacore.parcel.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
