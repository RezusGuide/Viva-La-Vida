package dev.rezus.vivacore.village.npc;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.Builds;
import dev.rezus.vivacore.village.Plot;
import dev.rezus.vivacore.village.VillageNetwork;
import dev.rezus.vivacore.zhiva.ZhivaStory;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Листы для кузнеца: каким игрок хочет своё оружие. Предмет — по одному на игрока, но это только бланк: ответы лежат в мире по UUID
 * ({@link SmithData}), потерянный лист их не уносит. Недописанное сохраняется само. Отдают лист кузнецу лично; потом его можно исправить у
 * кузнеца же, пока оператор не закрыл приём. {@code /viva admin smith} — прочесть все листы, сохранить их в файл, закрыть и открыть приём.
 */
public final class SmithSheets {
    private SmithSheets() {}

    /** Кузнец берёт лист из рук не дальше стольких блоков. */
    private static final double REACH = 8;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"), FILE = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss");

    /** Сам бланк: ПКМ — открыть свои ответы. Чужой лист открывает тоже свои. */
    public static final class Blank extends Item {
        public Blank(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer p) show(p);
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("vivacore.smith.sheet.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }

    // ---------------------------------------------------------------- лист

    /** Кузнец даёт лист в первый раз: заводится запись, первая строка — ник. */
    static void first(ServerPlayer p) {
        SmithData d = SmithData.get(p.server);
        SmithData.Sheet s = d.sheets.computeIfAbsent(p.getUUID(), id -> new SmithData.Sheet());
        s.name = p.getGameProfile().getName();
        if (s.answers.getFirst().isBlank()) s.answers.set(0, s.name);
        d.setDirty();
        if (!has(p)) give(p);
        ZhivaStory.smith(p, "smith.idea");
    }

    static void give(ServerPlayer p) {
        ItemStack s = new ItemStack(Builds.SHEET.get());
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    static boolean has(ServerPlayer p) {
        return p.getInventory().countItem(Builds.SHEET.get()) > 0;
    }

    /** Открыть лист. Кузнец его этому игроку не давал — чужая бумажка, читать нечего. */
    static void show(ServerPlayer p) {
        SmithData d = SmithData.get(p.server);
        SmithData.Sheet s = d.sheets.get(p.getUUID());
        if (s == null) p.displayClientMessage(Component.translatable("vivacore.smith.sheet.not_yours"), true);
        else VillageNetwork.sheet(p, List.copyOf(s.answers), d.closed);
    }

    /** Лист с клиента: проверяем всё заново. */
    public static void receive(ServerPlayer p, List<String> answers, boolean give) {
        SmithData d = SmithData.get(p.server);
        SmithData.Sheet s = d.sheets.get(p.getUUID());
        if (s == null || answers.size() != SmithData.QUESTIONS) return;
        List<String> now = answers.stream().map(SmithSheets::clean).toList();
        if (d.closed) { // закрыли, пока он писал: недописанный черновик бережём, отданный лист уже не трогаем
            if (!s.given) write(d, s, now);
            speak(p, Smith.say(s.given ? "idea.locked" : "idea.closed"));
            return;
        }
        if (s.given && now.equals(s.answers)) return;
        if (s.given && !give) { // исправления отданного листа — только по кнопке
            p.displayClientMessage(Smith.say("sheet.kept"), false);
            return;
        }
        if (s.given && now.stream().anyMatch(String::isBlank)) {
            p.displayClientMessage(empty(now), true);
            return;
        }
        if (s.given) {
            write(d, s, now);
            speak(p, hand(p, d, s));
            return;
        }
        write(d, s, now);
        if (!give) {
            p.displayClientMessage(Smith.say("sheet.saved"), true);
        } else if (!s.empty().isEmpty()) {
            p.displayClientMessage(empty(now), true);
        } else if (near(p) == null) {
            p.displayClientMessage(Smith.say("sheet.far"), true); // дописан: кузнец возьмёт его сам при встрече
        } else {
            speak(p, hand(p, d, s));
        }
    }

    private static void write(SmithData d, SmithData.Sheet s, List<String> now) {
        for (int i = 0; i < SmithData.QUESTIONS; i++) s.answers.set(i, now.get(i));
        d.setDirty();
    }

    /** Одна строка без управляющих знаков и цветовых кодов, не длиннее положенного. */
    static String clean(String s) {
        String one = StringUtil.filterText(s.replace('\n', ' ').replace('\r', ' ')).strip();
        return one.length() > VillageNetwork.ANSWER ? one.substring(0, VillageNetwork.ANSWER) : one;
    }

    private static Component empty(List<String> answers) {
        String n = java.util.stream.IntStream.range(0, answers.size()).filter(i -> answers.get(i).isBlank()).mapToObj(i -> String.valueOf(i + 1)).collect(Collectors.joining(", "));
        return Component.translatable("vivacore.smith.sheet.empty", n);
    }

    /** Лист у кузнеца: предмет он забирает, запись — «отдан» (или «исправлен»). Возвращает его слова. */
    static Component hand(ServerPlayer p, SmithData d, SmithData.Sheet s) {
        boolean again = s.given;
        if (again) s.edits++;
        s.given = true;
        s.at = System.currentTimeMillis();
        s.name = p.getGameProfile().getName();
        d.setDirty();
        p.getInventory().clearOrCountMatchingItems(x -> x.is(Builds.SHEET.get()), -1, p.inventoryMenu.getCraftSlots());
        VivaCore.LOGGER.info("Viva Core: лист для кузнеца {}: {}", again ? "исправлен" : "отдан", s.name);
        return Smith.say(again ? "idea.changed" : "idea.taken." + (1 + p.getRandom().nextInt(3)));
    }

    private static Resident near(ServerPlayer p) {
        Resident r = Population.find(p.serverLevel(), Smith.ID);
        return r != null && r.distanceTo(p) <= REACH ? r : null;
    }

    /** Его слова: он рядом — в окне разговора, отошёл — в чат. */
    private static void speak(ServerPlayer p, Component line) {
        Resident r = near(p);
        if (r != null) Smith.send(p, r, line);
        else p.sendSystemMessage(Component.translatable("vivacore.resident.smith.name").append(": ").append(line));
    }

    // ---------------------------------------------------------------- оператор

    static void commands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("viva").then(Commands.literal("admin").then(Commands.literal("smith")
                .requires(s -> s.hasPermission(VivaConfig.homeCommandPermission()))
                .executes(SmithSheets::status)
                .then(Commands.literal("sheets").executes(SmithSheets::list))
                .then(Commands.literal("close").executes(ctx -> close(ctx, true)))
                .then(Commands.literal("open").executes(ctx -> close(ctx, false)))
                .then(Commands.literal("ready").then(Commands.literal("on").executes(ctx -> ready(ctx, true))).then(Commands.literal("off").executes(ctx -> ready(ctx, false))))
                .then(Commands.literal("camp").executes(SmithSheets::camp)))));
    }

    private static Component msg(String what, Object... args) {
        return Component.translatable("vivacore.smith.command." + what, args);
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        SmithData d = SmithData.get(server);
        BlockPos camp = d.camp;
        Component where = !Smith.enabled() ? msg("off") : d.joined ? msg("joined") : camp == null ? msg("searching") : msg("camp", camp.getX(), camp.getY(), camp.getZ());
        Plot plot = Builds.smithy(server);
        ctx.getSource().sendSuccess(() -> where, false);
        ctx.getSource().sendSuccess(() -> msg("smithy", plot == null ? msg("smithy.none") : Component.translatable("vivacore.build.state." + plot.state.name().toLowerCase(java.util.Locale.ROOT))), false);
        long given = d.sheets.values().stream().filter(s -> s.given).count();
        ctx.getSource().sendSuccess(() -> msg("sheets", given, d.sheets.size(), msg(d.closed ? "closed" : "opened"), msg(d.ready && Smith.weapons ? "ready" : "not_ready")), false);
        return (int) given;
    }

    /** Все листы — в чат и в файл рядом с сервером. */
    private static int list(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        SmithData d = SmithData.get(server);
        if (d.sheets.isEmpty()) {
            ctx.getSource().sendFailure(msg("none"));
            return 0;
        }
        for (SmithData.Sheet s : d.sheets.values()) {
            ctx.getSource().sendSuccess(() -> msg("sheet", s.name, msg(s.given ? "given" : "draft")).copy().withStyle(ChatFormatting.GOLD), false);
            for (int i = 0; i < SmithData.QUESTIONS; i++) {
                String a = s.answers.get(i);
                Component line = Component.translatable("vivacore.smith.sheet." + (i + 1)).withStyle(ChatFormatting.GRAY).append(" ")
                        .append(Component.literal(a.isBlank() ? "—" : a).withStyle(ChatFormatting.WHITE));
                ctx.getSource().sendSuccess(() -> line, false);
            }
        }
        try {
            Path file = save(server.getServerDirectory().resolve("smith-sheets"), d);
            ctx.getSource().sendSuccess(() -> msg("saved", file.toString()), true);
        } catch (IOException e) {
            VivaCore.LOGGER.error("Viva Core: листы кузнеца не сохранены", e);
            ctx.getSource().sendFailure(msg("save_failed", String.valueOf(e.getMessage())));
        }
        return d.sheets.size();
    }

    private static final List<String> QUESTIONS = List.of("Чья вещь", "Что это", "Как зовут", "Как выглядит", "Что умеет", "Чем платит (слабость)", "Что выбить");

    /** Новый файл на каждый раз: прежние не затираем. */
    static Path save(Path dir, SmithData d) throws IOException {
        Files.createDirectories(dir);
        ZoneId zone = ZoneId.of("+06:00");
        StringBuilder out = new StringBuilder("# Листы для кузнеца, ").append(TIME.format(Instant.now().atZone(zone))).append("\n\nПриём ").append(d.closed ? "закрыт" : "открыт").append(".\n");
        d.sheets.forEach((id, s) -> {
            out.append("\n## ").append(s.name).append("\n\nUUID ").append(id).append(". ");
            if (s.given) out.append("Отдан ").append(TIME.format(Instant.ofEpochMilli(s.at).atZone(zone))).append(s.edits > 0 ? ", исправлен раз: " + s.edits : "").append(".\n\n");
            else out.append("Черновик, кузнецу не отдан.\n\n");
            for (int i = 0; i < SmithData.QUESTIONS; i++) out.append(i + 1).append(". ").append(QUESTIONS.get(i)).append(": ").append(s.answers.get(i).isBlank() ? "—" : s.answers.get(i)).append('\n');
        });
        Path file = dir.resolve(FILE.format(Instant.now().atZone(zone)) + ".md");
        Files.writeString(file, out, StandardCharsets.UTF_8);
        return file;
    }

    private static int close(CommandContext<CommandSourceStack> ctx, boolean closed) {
        SmithData d = SmithData.get(ctx.getSource().getServer());
        d.closed = closed;
        d.setDirty();
        ctx.getSource().sendSuccess(() -> msg(closed ? "closed.done" : "opened.done"), true);
        return 1;
    }

    /** «Оружие готово»: пока выдавать нечего — не включается, иначе кузнец позовёт забирать пустоту. */
    private static int ready(CommandContext<CommandSourceStack> ctx, boolean on) {
        if (on && !Smith.weapons) {
            ctx.getSource().sendFailure(msg("ready.nothing"));
            return 0;
        }
        SmithData d = SmithData.get(ctx.getSource().getServer());
        d.ready = on;
        d.setDirty();
        ctx.getSource().sendSuccess(() -> msg(on ? "ready.done" : "not_ready.done"), true);
        return 1;
    }

    /** Поставить стоянку там, где стоит оператор: если место не нашлось само или не нравится. */
    private static int camp(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        SmithData d = SmithData.get(ctx.getSource().getServer());
        BlockPos at = BlockPos.containing(ctx.getSource().getPosition());
        if (level.dimension() != Level.OVERWORLD || d.joined || !Smith.enabled() || SmithCamp.blocked(level, at)) {
            ctx.getSource().sendFailure(msg(!Smith.enabled() ? "off" : d.joined ? "joined" : "camp.bad"));
            return 0;
        }
        move(level, d, at);
        ctx.getSource().sendSuccess(() -> msg("camp", at.getX(), at.getY(), at.getZ()), true);
        return 1;
    }

    /** Сменить стоянку: прежний исчезает (или не пустит мир, если он в незагруженном чанке), на новом месте сядет через секунду. */
    static void move(ServerLevel level, SmithData d, BlockPos at) {
        ResidentData data = ResidentData.get(level.getServer());
        ResidentData.Entry e = data.entry(Smith.ID);
        Entity old = e.uuid == null ? null : level.getEntity(e.uuid);
        if (old != null) old.discard();
        e.uuid = null;
        data.setDirty();
        d.camp = at.immutable();
        d.setDirty();
    }
}
