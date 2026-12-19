package dev.rezus.vivacore.journal;

import dev.rezus.vivacore.VivaRegistries;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredItem;

/** Предметы журнала: модуль памяти ОРИОНа (читает терминал кода или консоль отсека), дневники экипажа и заражённых. */
public final class JournalItems {
    private JournalItems() {}

    public static final DeferredItem<Item> MEMORY_MODULE = item("memory_module", Journal.MODULE, Rarity.UNCOMMON);
    public static final DeferredItem<Item> CREW_DIARY = item("crew_diary", Journal.DIARY, Rarity.COMMON);
    public static final DeferredItem<Item> INFECTED_DIARY = item("infected_diary", Journal.INFECTED, Rarity.COMMON);

    public static List<Supplier<? extends Item>> all() {
        return List.of(MEMORY_MODULE, CREW_DIARY, INFECTED_DIARY);
    }

    public static void init() {}

    private static DeferredItem<Item> item(String name, String source, Rarity rarity) {
        return VivaRegistries.ITEMS.register(name, () -> new Record(new Item.Properties().stacksTo(16).rarity(rarity), name, source));
    }

    private static final class Record extends Item {
        private final String name, source;

        Record(Properties p, String name, String source) {
            super(p);
            this.name = name;
            this.source = source;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer p) {
                if (source.equals(Journal.MODULE)) p.displayClientMessage(Component.translatable("vivacore.journal.module.terminal"), true);
                else if (Journal.study(p, source)) stack.consume(1, p);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.vivacore." + name + ".use").withStyle(ChatFormatting.GRAY));
        }
    }
}
