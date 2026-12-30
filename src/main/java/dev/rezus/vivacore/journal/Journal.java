package dev.rezus.vivacore.journal;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.knowledge.KnowledgePages;
import dev.rezus.vivacore.knowledge.Tablet;
import dev.rezus.vivacore.orion.block.OrionBlocks;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.Structures;
import dev.rezus.vivacore.zhiva.Zhiva;
import dev.rezus.vivacore.zhiva.ZhivaCloseness;
import dev.rezus.vivacore.zhiva.ZhivaState;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * «Журнал» Летописи (задача 23, п. 3; заметка 20, п. 5): записи ОРИОНа, экипажа, заражённых и Живы. Список — датапак
 * {@code data/vivacore/journal/*.json} (делает tools/journal/gen.py), тексты — lang. Открытое хранится у игрока
 * (attachment {@code vivacore:journal}). Запись открывается, только если её стадия уже наступила на сервере. Считается по
 * действиям игрока, периодических проверок нет. Номеров в «09 Тесты» нет — {@code JournalGameTests}.
 */
public final class Journal {
    private Journal() {}

    public enum Section {
        ORION, CREW, INFECTED, ZHIVA, VILLAGE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Откуда запись: предмет, терминал, близость с Живой или рассказ старосты. */
    public static final String MODULE = "module", DIARY = "diary", INFECTED = "infected", POD = "pod", LAB = "lab", BOND = "bond", ELDER = "elder", EARLY = "early", HINT = "hint", FINALE = "finale", DEFENCE = "defence", GUNSHIP = "gunship", COUNTDOWN = "countdown";

    /**
     * @param bond  уровень близости с Живой (0 — не нужен)
     * @param truth только когда правда о Живе открыта
     */
    public record Entry(String id, Section section, String source, int stage, int order, int bond, boolean truth) {
        public Component title() {
            return Component.translatable("vivacore.journal.entry." + id);
        }

        static Entry parse(String id, JsonObject o) {
            return new Entry(id, Section.valueOf(GsonHelper.getAsString(o, "section").toUpperCase(Locale.ROOT)), GsonHelper.getAsString(o, "source"),
                    GsonHelper.getAsInt(o, "stage"), GsonHelper.getAsInt(o, "order", 0), GsonHelper.getAsInt(o, "bond", 0), GsonHelper.getAsBoolean(o, "truth", false));
        }
    }

    private static volatile List<Entry> entries = List.of();

    /** Все записи: по разделам, внутри — по стадии и порядку в entries.py. */
    public static List<Entry> entries() {
        return entries;
    }

    private static final class Loader extends SimpleJsonResourceReloadListener {
        Loader() {
            super(new Gson(), "journal");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            List<Entry> out = new ArrayList<>();
            files.forEach((id, json) -> {
                if (!id.getNamespace().equals(VivaCore.MOD_ID)) return;
                try {
                    out.add(Entry.parse(id.getPath(), json.getAsJsonObject()));
                } catch (RuntimeException e) {
                    VivaCore.LOGGER.error("Viva Core: запись журнала {} не прочитана: {}", id, e.toString());
                }
            });
            out.sort(Comparator.comparing(Entry::section).thenComparingInt(Entry::stage).thenComparingInt(Entry::order));
            entries = List.copyOf(out);
            VivaCore.LOGGER.info("Viva Core: записей журнала — {}", out.size());
        }
    }

    public static void register(IEventBus bus) {
        bus.addListener((AddReloadListenerEvent e) -> e.addListener(new Loader()));
        bus.addListener(EventPriority.HIGH, Journal::onRightClickBlock);
        bus.addListener(Journal::onDrops);
    }

    // ---------------------------------------------------------------- что открыто

    public static Set<String> opened(ServerPlayer p) {
        return p.getData(VivaRegistries.JOURNAL).ids();
    }

    /** Можно ли открыть сейчас: стадия сервера, а для Живы — близость и правда. */
    static boolean available(ServerPlayer p, Entry e) {
        return e.stage() <= ServerStage.get(p.server)
                && (e.bond() <= 0 || ZhivaCloseness.present(p) && ZhivaCloseness.level(p) >= e.bond())
                && (!e.truth() || Zhiva.state(p) == ZhivaState.REVEALED);
    }

    /** Следующая запись источника: по порядку стадий, ещё не открытая этим игроком. */
    @Nullable
    public static Entry next(ServerPlayer p, String source) {
        Set<String> have = opened(p);
        for (Entry e : entries) if (e.source().equals(source) && !have.contains(e.id()) && available(p, e)) return e;
        return null;
    }

    /** Открыта ли у игрока хоть одна запись этого источника. */
    public static boolean has(ServerPlayer p, String source) {
        Set<String> have = opened(p);
        return entries.stream().anyMatch(e -> e.source().equals(source) && have.contains(e.id()));
    }

    /** Ещё раз сказать о записях источника, которые уже открыты. */
    public static void remind(ServerPlayer p, String source) {
        Set<String> have = opened(p);
        for (Entry e : entries) if (e.source().equals(source) && have.contains(e.id())) tell(p, e);
    }

    /** Открыть запись и сказать об этом. false — уже открыта. */
    public static boolean open(ServerPlayer p, Entry e) {
        JournalData d = p.getData(VivaRegistries.JOURNAL);
        if (d.ids().contains(e.id())) return false;
        p.setData(VivaRegistries.JOURNAL, d.with(e.id()));
        tell(p, e);
        return true;
    }

    private static void tell(ServerPlayer p, Entry e) {
        Component link = Component.literal("[").append(e.title()).append("]").withStyle(s -> s.withColor(ChatFormatting.AQUA)
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("vivacore.journal.new.hover")))
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/viva journal open " + e.id())));
        p.sendSystemMessage(Component.translatable("vivacore.journal.new", link));
        p.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.9f);
    }

    /** Прочесть предмет или экран: следующая запись источника. false — сейчас читать нечего (сообщение сказано). */
    public static boolean study(ServerPlayer p, String source) {
        Entry e = next(p, source);
        if (e != null) return open(p, e);
        Set<String> have = opened(p);
        boolean later = entries.stream().anyMatch(x -> x.source().equals(source) && !have.contains(x.id()));
        p.displayClientMessage(Component.translatable("vivacore.journal." + (later ? "later." : "done.") + source), true);
        return false;
    }

    /** Воспоминания Живы по уровню близости: после нового знания и при открытии Летописи. */
    public static void checkBond(ServerPlayer p) {
        for (Entry e; (e = next(p, BOND)) != null; ) open(p, e);
    }

    /** Подсказки стадии (Н7): открываются сами, когда стадия наступила. */
    public static void checkHints(ServerPlayer p) {
        for (Entry e; (e = next(p, HINT)) != null; ) open(p, e);
    }

    // ---------------------------------------------------------------- терминалы

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        BlockState state = event.getLevel().getBlockState(event.getPos());
        boolean lab = state.is(OrionBlocks.CODE_TERMINAL.get()), pod = state.is(OrionBlocks.DEAD_CONSOLE.get());
        if (!lab && !pod) return;
        boolean module = event.getItemStack().is(JournalItems.MEMORY_MODULE.get());
        // терминал кода без модуля открывает свой экран, приседающий с блоком в руке — строит
        boolean console = pod && event.getHand() == InteractionHand.MAIN_HAND && !event.getEntity().isSecondaryUseActive();
        if (event.getEntity() instanceof ServerPlayer p && !p.isSpectator()) use(p, event.getPos(), event.getItemStack(), lab, module, console);
        if (module || console) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        }
    }

    private static void use(ServerPlayer p, BlockPos pos, ItemStack stack, boolean lab, boolean module, boolean console) {
        if (module) {
            // терминал читает модуль, даже если на нём уже отменили программу
            p.level().playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 1f, 1.6f);
            if (study(p, MODULE)) stack.consume(1, p);
        } else if (lab) {
            Entry e = next(p, LAB); // первое использование; экран терминала не перебиваем
            if (e != null) open(p, e);
        } else if (console) {
            p.level().playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6f, 0.7f);
            study(p, POD);
        }
    }

    // ---------------------------------------------------------------- добыча

    /** Строка «моб|предмет|шанс»: моб — id или «мод:*»; первая подходящая. */
    record Drop(Item item, double chance) {
        @Nullable
        static Drop of(String mob, Collection<? extends String> table) {
            for (String line : table) {
                String[] p = line.split("\\|");
                if (p.length != 3) continue;
                String id = p[0].trim();
                if (!id.equals(mob) && !(id.endsWith("*") && mob.startsWith(id.substring(0, id.length() - 1)))) continue;
                ResourceLocation item = ResourceLocation.tryParse(p[1].trim());
                try {
                    return item == null || !BuiltInRegistries.ITEM.containsKey(item) ? null
                            : new Drop(BuiltInRegistries.ITEM.get(item), Double.parseDouble(p[2].trim()));
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            return null;
        }
    }

    private static void onDrops(LivingDropsEvent event) {
        Entity dead = event.getEntity();
        if (dead.level().isClientSide() || dead instanceof net.minecraft.world.entity.player.Player) return;
        Drop d = Drop.of(BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()).toString(), VivaConfig.journalMobs());
        if (d == null || KnowledgePages.killer(event.getEntity(), event.getSource()) == null) return;
        double chance = d.chance();
        if (d.item() == JournalItems.INFECTED_DIARY.get() && nearNexus(dead)) chance *= VivaConfig.journalNexusFactor();
        if (dead.level().random.nextDouble() >= chance) return;
        ItemEntity item = new ItemEntity(dead.level(), dead.getX(), dead.getY() + 0.5, dead.getZ(), new ItemStack(d.item()));
        item.setDefaultPickUpDelay();
        event.getDrops().add(item);
    }

    private static boolean nearNexus(Entity e) {
        BlockPos core = Structures.cache(e.getServer()).nexusCore();
        double r = VivaConfig.journalNexusRadius();
        return core != null && e.level().dimension() == net.minecraft.world.level.Level.OVERWORLD
                && Math.hypot(e.getX() - core.getX(), e.getZ() - core.getZ()) <= r;
    }

    // ---------------------------------------------------------------- команды

    /** Игрок: /viva journal [open &lt;id&gt;] — так открывает запись щелчок в чате. */
    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("journal")
                .executes(ctx -> Tablet.open(ctx.getSource().getPlayerOrException(), Tablet.PAGE_JOURNAL) ? 1 : 0)
                .then(Commands.literal("open").then(Commands.argument("id", StringArgumentType.word())
                        .executes(ctx -> Tablet.open(ctx.getSource().getPlayerOrException(),
                                Tablet.PAGE_JOURNAL + "/" + StringArgumentType.getString(ctx, "id")) ? 1 : 0)));
    }

    /** Оператор: /viva admin journal grant &lt;игроки&gt; &lt;id|all&gt; и clear &lt;игроки&gt;. Стадию не проверяет. */
    public static LiteralArgumentBuilder<CommandSourceStack> admin() {
        return Commands.literal("journal")
                .requires(src -> src.hasPermission(VivaConfig.knowledgeCommandPermission()))
                .then(Commands.literal("grant").then(Commands.argument("players", EntityArgument.players())
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                        java.util.stream.Stream.concat(java.util.stream.Stream.of("all"), entries.stream().map(Entry::id)), b))
                                .executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    int n = 0;
                                    for (ServerPlayer p : EntityArgument.getPlayers(ctx, "players")) {
                                        for (Entry e : entries) if ((id.equals("all") || e.id().equals(id)) && open(p, e)) n++;
                                    }
                                    int count = n;
                                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.journal.command.granted", count), true);
                                    return n;
                                }))))
                .then(Commands.literal("clear").then(Commands.argument("players", EntityArgument.players()).executes(ctx -> {
                    var players = EntityArgument.getPlayers(ctx, "players");
                    for (ServerPlayer p : players) p.setData(VivaRegistries.JOURNAL, JournalData.EMPTY);
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.journal.command.cleared", players.size()), true);
                    return players.size();
                })));
    }
}
