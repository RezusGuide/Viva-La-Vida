package dev.rezus.vivacore.schematic;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.foundation.utility.CreatePaths;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.knowledge.ItemStages;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Готовые чертежи Create в наградах (задача 23, п. 5). Проверено по Create 6.0.10: {@code SchematicItem.loadSchematic} на сервере
 * читает {@code schematics/uploaded/<владелец>/<файл>}, и ни предмет, ни пушка не сверяют владельца с игроком — чертёж с владельцем
 * «vlv» ставит любой. Но клиент читает тот же файл из своей {@code schematics/}: без него виден только контур. Поэтому, когда
 * такой чертёж оказывается в руке, сервер присылает файл ({@link SchematicNetwork}).
 * <p>
 * Номеров в «09 Тесты» нет — {@code SchematicGameTests}.
 */
public final class Schematics {
    private Schematics() {}

    public static final String OWNER = "vlv";
    /** Приставка бережёт файлы игрока: клиент пишет в свою папку только такие имена. */
    private static final Pattern NAME = Pattern.compile("vlv_[a-z0-9_]{1,60}\\.nbt");
    /** Предел пакета сервер → клиент — 1 МиБ. Больше — чертёж работает, но без предпросмотра. */
    private static final int MAX_BYTES = 1_000_000;

    private static final DynamicCommandExceptionType NO_FILE = new DynamicCommandExceptionType(f -> Component.translatable("vivacore.schematic.no_file", f));
    /** Какие файлы игрок уже получил в этом заходе. */
    private static final Map<UUID, Set<String>> SENT = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(Schematics::onHold);
        bus.addListener((ServerStartedEvent e) -> unpack(e.getServer()));
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    public static boolean validName(String file) {
        return NAME.matcher(file).matches();
    }

    static Path dir() {
        return CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve(OWNER);
    }

    /** Чертежи из мода (data/vivacore/schematics) — в папку сервера, если таких файлов там ещё нет. */
    static void unpack(MinecraftServer server) {
        server.getResourceManager().listResources("schematics", id -> id.getNamespace().equals(VivaCore.MOD_ID) && id.getPath().endsWith(".nbt")).forEach((id, res) -> {
            Path to = dir().resolve(id.getPath().substring("schematics/".length()));
            if (Files.exists(to)) return;
            try (var in = res.open()) {
                Files.createDirectories(dir());
                Files.copy(in, to);
            } catch (IOException e) {
                VivaCore.LOGGER.error("Viva Core: чертёж {} не скопирован: {}", to, e.toString());
            }
        });
    }

    static List<String> files() {
        if (!Files.isDirectory(dir())) return List.of();
        try (Stream<Path> s = Files.list(dir())) {
            return s.map(p -> p.getFileName().toString()).filter(Schematics::validName).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** Предмет-чертёж с владельцем «vlv»: имя — из lang {@code vivacore.schematic.<файл без .nbt>}, иначе имя файла. */
    public static ItemStack item(Level level, String file) {
        ItemStack s = SchematicItem.create(level, file, OWNER);
        String id = file.substring(0, file.length() - 4);
        s.set(DataComponents.ITEM_NAME, Component.translatableWithFallback("vivacore.schematic." + id, id));
        return s;
    }

    /** С какой стадии открыты все блоки чертежа — раньше выдавать незачем. 0 — файл не прочитан. */
    static int stage(MinecraftServer server, String file) {
        try {
            CompoundTag nbt = NbtIo.readCompressed(dir().resolve(file), NbtAccounter.create(64L << 20));
            ListTag palette = nbt.getList("palette", Tag.TAG_COMPOUND);
            if (palette.isEmpty()) return 0;
            int stage = 1;
            for (Tag t : palette) {
                ResourceLocation id = ResourceLocation.tryParse(((CompoundTag) t).getString("Name"));
                if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) continue;
                stage = Math.max(stage, stage(server, BuiltInRegistries.BLOCK.get(id)));
            }
            return stage;
        } catch (IOException e) {
            return 0;
        }
    }

    private static int stage(MinecraftServer server, Block block) {
        List<Knowledge> list = KnowledgeManager.index(server).of(block);
        return list.isEmpty() ? ItemStages.stageOf(block) : list.stream().mapToInt(Knowledge::stage).min().orElse(1);
    }

    // ---------------------------------------------------------------- предпросмотр

    private static void onHold(LivingEquipmentChangeEvent e) {
        if (e.getSlot() != EquipmentSlot.MAINHAND || !(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack s = e.getTo();
        String file = s.get(AllDataComponents.SCHEMATIC_FILE);
        if (file == null || !OWNER.equals(s.get(AllDataComponents.SCHEMATIC_OWNER)) || !validName(file)) return;
        if (!SENT.computeIfAbsent(p.getUUID(), k -> new HashSet<>()).add(file)) return;
        Path path = dir().resolve(file);
        try {
            if (Files.size(path) > MAX_BYTES) {
                VivaCore.LOGGER.warn("Viva Core: чертёж {} больше 1 МБ — без предпросмотра у игроков", file);
                return;
            }
            if (p.connection.hasChannel(SchematicNetwork.File.TYPE)) PacketDistributor.sendToPlayer(p, new SchematicNetwork.File(file, Files.readAllBytes(path)));
        } catch (IOException ex) {
            VivaCore.LOGGER.warn("Viva Core: чертёж {} не прочитан: {}", file, ex.toString());
        }
    }

    /** Клиент: положить файл туда, где его ищет Create. */
    static void save(String file, byte[] data) {
        if (!validName(file)) return;
        Path to = CreatePaths.SCHEMATICS_DIR.resolve(file);
        try {
            if (Files.exists(to) && java.util.Arrays.equals(Files.readAllBytes(to), data)) return;
            Files.createDirectories(CreatePaths.SCHEMATICS_DIR);
            Files.write(to, data);
        } catch (IOException e) {
            VivaCore.LOGGER.warn("Viva Core: чертёж {} не сохранён: {}", file, e.toString());
        }
    }

    // ---------------------------------------------------------------- команды

    /** /viva admin schematic list | give &lt;игроки&gt; &lt;файл&gt; — вторую ставят наградой-командой в квест. */
    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("schematic")
                .requires(src -> src.hasPermission(VivaConfig.homeCommandPermission()))
                .then(Commands.literal("list").executes(ctx -> {
                    List<String> files = files();
                    var src = ctx.getSource();
                    src.sendSuccess(() -> Component.translatable("vivacore.schematic.list", files.size(), dir().toString()), false);
                    for (String f : files) {
                        int stage = stage(src.getServer(), f);
                        src.sendSuccess(() -> stage == 0 ? Component.translatable("vivacore.schematic.broken", f)
                                : Component.translatable("vivacore.schematic.row", f, stage), false);
                    }
                    return files.size();
                }))
                .then(Commands.literal("give").then(Commands.argument("players", EntityArgument.players())
                        .then(Commands.argument("file", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(files(), b))
                                .executes(ctx -> {
                                    String file = StringArgumentType.getString(ctx, "file");
                                    if (!files().contains(file)) throw NO_FILE.create(file);
                                    var players = EntityArgument.getPlayers(ctx, "players");
                                    for (ServerPlayer p : players) {
                                        ItemStack s = item(p.level(), file);
                                        if (!p.getInventory().add(s)) p.drop(s, false);
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.schematic.given", file, players.size()), true);
                                    return players.size();
                                }))));
    }
}
