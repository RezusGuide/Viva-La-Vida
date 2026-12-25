package dev.rezus.vivacore.village;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.knowledge.KnowledgePages;
import dev.rezus.vivacore.shop.ShopEntry;
import dev.rezus.vivacore.shop.Stall;
import dev.rezus.vivacore.village.npc.ResidentConfig;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Что здание даёт игроку после печати (Р4): по одной вещи на здание. Пользуются тем же, без чего староста здание не открыл: таверна — очаг
 * (блюдо дня), банк — любой сундук (своя ячейка), библиотека — полка (страница знания раз в неделю), амбар — стог (семена и скупка урожая),
 * лавка — прилавок (больше товаров, {@link Stall}). С Shift блок работает как обычно. Числа и списки — {@link ResidentConfig}, раздел жителей.
 * Номеров в «09 Тесты» нет — {@code PerkGameTests}.
 */
public final class Perks {
    private Perks() {}

    /** Когда игрок последний раз ел блюдо дня и брал страницу (игровые дни); −1 — ни разу. */
    public record Progress(long dish, long page) {
        public static final Progress EMPTY = new Progress(-1, -1);
        public static final Codec<Progress> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.optionalFieldOf("dish", -1L).forGetter(Progress::dish),
                Codec.LONG.optionalFieldOf("page", -1L).forGetter(Progress::page)).apply(i, Progress::new));
    }

    /** Блюдо дня: строка «id|эффект|уровень|секунд», название — lang {@code vivacore.dish.<id>}. */
    public record Dish(String id, Holder<MobEffect> effect, int level, int seconds) {
        @Nullable
        public static Dish parse(String line) {
            String[] p = line.split("\\|");
            ResourceLocation id = p.length == 4 && p[0].trim().matches("[a-z0-9_]+") ? ResourceLocation.tryParse(p[1].trim()) : null;
            Holder<MobEffect> effect = id == null ? null : BuiltInRegistries.MOB_EFFECT.getHolder(id).orElse(null);
            if (effect == null) return null;
            try {
                int level = Integer.parseInt(p[2].trim()), seconds = Integer.parseInt(p[3].trim());
                return level < 1 || level > 5 || seconds < 1 ? null : new Dish(p[0].trim(), effect, level, seconds);
            } catch (NumberFormatException e) {
                return null;
            }
        }

        Component title() {
            return Component.translatable("vivacore.dish." + id);
        }
    }

    /** Мест в ячейке хранится всегда столько; сколько видно — {@code bankRows}. */
    public static final int CELL = 54;
    /** Кому этот щелчок уже засчитан: вторую руку на него же не пускаем (факел из неё встал бы на стог). */
    private static final Map<UUID, Long> USED = new HashMap<>();

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGH, Perks::onUse); // раньше кражи: ячейка — не сундук деревни
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> USED.remove(e.getEntity().getUUID()));
    }

    // ---------------------------------------------------------------- здания

    /** Здание этого типа построено игроками и принято. */
    public static boolean built(MinecraftServer server, Marks.Kind kind) {
        return kinds(server).contains(kind);
    }

    private static Set<Marks.Kind> kinds(MinecraftServer server) {
        Set<Marks.Kind> out = EnumSet.noneOf(Marks.Kind.class);
        for (Plot p : VillageData.get(server).plots) {
            Building b = p.state == Plot.State.ACCEPTED ? Builds.building(p.building) : null;
            if (b != null && !Builds.closed(server, b.kind())) out.add(b.kind()); // перестраивают — пока не пользуются
        }
        return out;
    }

    /** Готовое (или ждущее печати) здание, где стоит блок. */
    @Nullable
    private static Plot plot(MinecraftServer server, BlockPos at) {
        List<Plot> plots = VillageData.get(server).plots;
        for (int i = plots.size() - 1; i >= 0; i--) {
            Plot p = plots.get(i);
            if (p.state == Plot.State.BUILDING && p.box.isInside(at)) return null; // перестраивают
            if ((p.state == Plot.State.ACCEPTED || p.state == Plot.State.OPEN) && p.box.isInside(at)) return p;
        }
        return null;
    }

    // ---------------------------------------------------------------- щелчок

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof net.neoforged.neoforge.common.util.FakePlayer || p.isSpectator() || p.isShiftKeyDown()) return;
        long now = p.server.getTickCount();
        boolean mine = e.getHand() == InteractionHand.MAIN_HAND ? use(p, e.getPos()) : now - USED.getOrDefault(p.getUUID(), -100L) <= 1;
        if (!mine) return;
        if (e.getHand() == InteractionHand.MAIN_HAND) {
            USED.put(p.getUUID(), now);
            p.swing(InteractionHand.MAIN_HAND, true);
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Щелчок по блоку. true — здание ответило, сам блок работать не должен. */
    static boolean use(ServerPlayer p, BlockPos at) {
        if (p.level().dimension() != Level.OVERWORLD) return false;
        Plot plot = plot(p.server, at);
        Building b = plot == null ? null : Builds.building(plot.building);
        if (b == null) return false;
        ServerLevel level = p.serverLevel();
        BlockState s = level.getBlockState(at);
        Set<String> is = new HashSet<>();
        Builds.needs(level, at, s, is);
        ItemStack hand = p.getMainHandItem();
        boolean right = switch (b.kind()) {
            case TAVERN -> is.contains("cook") && hand.isEmpty();
            case LIBRARY -> is.contains("books") && hand.isEmpty();
            case BANK -> is.contains("chest");
            case BARN -> is.contains("hay") && (!(hand.getItem() instanceof BlockItem) || trades(hand));
            default -> false;
        };
        if (!right) return false;
        boolean works = s.getMenuProvider(level, at) != null || s.getBlock() instanceof ChiseledBookShelfBlock; // печь, сундук, резная полка — у них есть своё дело
        if (plot.state == Plot.State.OPEN) {
            say(p, "vivacore.perk.soon", Builds.title(plot));
            return !works;
        }
        if (b.kind() == Marks.Kind.BANK) { // своё отдают любому
            cell(p, at);
            return true;
        }
        if (Reputation.elderSilent(p)) {
            say(p, "vivacore.perk.closed");
            return !works;
        }
        return switch (b.kind()) {
            case TAVERN -> dish(p) || !works;
            case LIBRARY -> page(p) || !works;
            default -> {
                Stall.barn(p, at.getCenter());
                yield true;
            }
        };
    }

    private static void say(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable(key, args), true);
    }

    // ---------------------------------------------------------------- таверна

    public static List<Dish> dishes() {
        List<Dish> out = new ArrayList<>();
        for (String line : ResidentConfig.get(ResidentConfig.TAVERN_DISHES)) {
            Dish d = Dish.parse(line);
            if (d != null) out.add(d);
        }
        return out;
    }

    @Nullable
    static Dish dish(long day) {
        List<Dish> all = dishes();
        return all.isEmpty() ? null : all.get((int) Math.floorMod(day, (long) all.size()));
    }

    /** Блюдо дня: раз в игровой день на игрока. false — сегодня уже ел. */
    private static boolean dish(ServerPlayer p) {
        long day = Builds.day(p.server);
        Progress pr = p.getData(VivaRegistries.PERKS);
        Dish d = dish(day);
        if (d == null) return false;
        if (pr.dish() == day) {
            say(p, "vivacore.perk.tavern.eaten", dish(day + 1).title());
            return false;
        }
        p.setData(VivaRegistries.PERKS, new Progress(day, pr.page()));
        p.getFoodData().eat(ResidentConfig.get(ResidentConfig.DISH_FOOD), 0.6f);
        p.addEffect(new MobEffectInstance(d.effect(), d.seconds() * 20, d.level() - 1));
        p.playNotifySound(SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.8f, 1f);
        p.sendSystemMessage(Component.translatable("vivacore.perk.tavern.dish", d.title(), d.effect().value().getDisplayName(), time(d.seconds())));
        return true;
    }

    private static String time(int seconds) {
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    // ---------------------------------------------------------------- библиотека

    /** Сколько игровых дней до следующей страницы; 0 — можно сейчас. */
    static long wait(ServerPlayer p) {
        long day = Builds.day(p.server), last = p.getData(VivaRegistries.PERKS).page();
        return last < 0 || day < last ? 0 : Math.max(0, last + ResidentConfig.get(ResidentConfig.LIBRARY_DAYS) - day);
    }

    /** Страница знания, которого у игрока ещё нет. false — рано или всё уже изучено. */
    private static boolean page(ServerPlayer p) {
        long wait = wait(p);
        if (wait > 0) {
            say(p, "vivacore.perk.library.later", wait);
            return false;
        }
        ItemStack page = KnowledgePages.page(p);
        if (page.isEmpty()) {
            say(p, "vivacore.perk.library.all");
            return false;
        }
        p.setData(VivaRegistries.PERKS, new Progress(p.getData(VivaRegistries.PERKS).dish(), Builds.day(p.server)));
        p.sendSystemMessage(Component.translatable("vivacore.perk.library.page", page.getHoverName()));
        if (!p.getInventory().add(page)) p.drop(page, false);
        p.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1f);
        return true;
    }

    // ---------------------------------------------------------------- амбар

    private static boolean trades(ItemStack hand) {
        for (String line : ResidentConfig.get(ResidentConfig.BARN_TRADE)) {
            ShopEntry e = ShopEntry.parse(line);
            if (e != null && BuiltInRegistries.ITEM.getKey(hand.getItem()).equals(e.item())) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- банк

    /** Ячейка игрока, открытая в банке: пишет в его данные сразу, при каждом изменении. */
    public static final class Cell extends SimpleContainer {
        private final ServerPlayer owner;
        private final BlockPos at;
        private final boolean ready;

        Cell(ServerPlayer owner, int rows, BlockPos at) {
            super(rows * 9);
            this.owner = owner;
            this.at = at;
            ItemStackHandler kept = owner.getData(VivaRegistries.BANK_CELL);
            for (int i = 0; i < getContainerSize(); i++) setItem(i, kept.getStackInSlot(i).copy());
            ready = true;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (!ready) return;
            ItemStackHandler kept = owner.getData(VivaRegistries.BANK_CELL);
            for (int i = 0; i < getContainerSize(); i++) kept.setStackInSlot(i, getItem(i).copy());
        }

        @Override
        public boolean stillValid(Player player) {
            return player == owner && player.level().dimension() == Level.OVERWORLD && player.distanceToSqr(at.getCenter()) <= 64;
        }
    }

    private static void cell(ServerPlayer p, BlockPos at) {
        int rows = ResidentConfig.get(ResidentConfig.BANK_ROWS);
        MenuType<ChestMenu> type = switch (rows) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4;
            case 5 -> MenuType.GENERIC_9x5;
            default -> MenuType.GENERIC_9x6;
        };
        p.openMenu(new SimpleMenuProvider((id, inv, who) -> new ChestMenu(type, id, inv, new Cell(p, rows, at), rows), Component.translatable("vivacore.perk.bank.title")));
        p.playNotifySound(SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.5f, 1.2f);
    }

    // ---------------------------------------------------------------- лавка: прилавок

    /**
     * Стройке лавки нужен прилавок, а старый с места не сдвинуть: староста даёт новый. null — не нужен или уже у кого-то из игроков.
     *
     * @param again прилавок на участке уже стоит, но игрок просит ещё раз: переставить
     */
    @Nullable
    static Component stall(ServerPlayer p, @Nullable Plot plot, boolean again) {
        Building b = plot == null || plot.state != Plot.State.BUILDING ? null : Builds.building(plot.building);
        if (b == null || b.kind() != Marks.Kind.SHOP) return null;
        BlockPos now = Stall.at(p.server);
        if (!again && now != null && plot.box.isInside(now)) return null;
        for (ServerPlayer other : p.server.getPlayerList().getPlayers()) if (other.getInventory().countItem(Stall.ITEM.get()) > 0) return null;
        if (p.getInventory().countItem(Stall.ITEM.get()) == 0) {
            ItemStack s = new ItemStack(Stall.ITEM.get());
            if (!p.getInventory().add(s)) p.drop(s, false);
        }
        return Component.translatable("vivacore.build.stall");
    }

    /** Ответ старосты и, если стройке нужен прилавок, слова о нём. */
    static Component help(ServerPlayer p, Plot plot, Component line, boolean again) {
        Component more = stall(p, plot, again);
        return more == null ? line : line.copy().append("\n\n").append(more);
    }

    /** Прилавок ставят только на участок идущей стройки лавки. */
    public static boolean stallHere(MinecraftServer server, BlockPos at) {
        Plot p = Builds.underway(server);
        Building b = p == null ? null : Builds.building(p.building);
        return b != null && b.kind() == Marks.Kind.SHOP && p.box.isInside(at);
    }

    // ---------------------------------------------------------------- староста и ход стройки

    /** Печать поставлена: сказать, чем теперь пользоваться. */
    static void accepted(MinecraftServer server, Plot plot) {
        Building b = Builds.building(plot.building);
        if (b == null) return;
        if (b.kind() == Marks.Kind.SHOP) settled(server, true);
        Component how = how(b.kind());
        if (how != null) server.getPlayerList().getPlayers().forEach(p -> p.sendSystemMessage(how));
    }

    static void returned(MinecraftServer server, Plot plot) {
        Building b = Builds.building(plot.building);
        if (b != null && b.kind() == Marks.Kind.SHOP) settled(server, false);
    }

    /** Стройка кончилась: лишние прилавки из сумок игроков — обратно старосте. */
    private static void settled(MinecraftServer server, boolean keep) {
        Stall.settled(server, keep);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.isCreative()) p.getInventory().clearOrCountMatchingItems(s -> s.is(Stall.ITEM.get()), -1, p.inventoryMenu.getCraftSlots());
        }
    }

    @Nullable
    private static Component how(Marks.Kind kind) {
        return switch (kind) {
            case TAVERN, SHOP, BANK, BARN -> Component.translatable("vivacore.perk." + kind.id());
            case LIBRARY -> Component.translatable("vivacore.perk.library", ResidentConfig.get(ResidentConfig.LIBRARY_DAYS));
            default -> null;
        };
    }

    static boolean any(MinecraftServer server) {
        return kinds(server).stream().anyMatch(k -> how(k) != null);
    }

    /** «Что у вас нового?»: чем пользоваться в построенных зданиях. */
    static Component list(MinecraftServer server) {
        var line = Component.translatable("vivacore.perk.list");
        for (Marks.Kind k : kinds(server)) if (how(k) != null) line.append("\n• ").append(how(k));
        return line;
    }
}
