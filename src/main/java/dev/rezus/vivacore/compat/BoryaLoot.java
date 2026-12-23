package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.knowledge.ItemStages;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeManager;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.stage.Stages;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Задача 22, п. 3: кот Боря, посланный в шахту (и на любую свою добычу: лес, урожай, клад), не приносит того, что ещё
 * закрыто стадией сервера. Правила здесь, применяет их форк кота: при старте сервера ставим хуки
 * {@code local.borya.BoryaApi.minedAs} и {@code lootItem} (рефлексия, мод не обязателен).
 * <ul>
 *   <li>Руда под маской ({@code knowledge.oreMasks}), чья стадия выше стадии сервера, для кота — маска: он её не
 *   ищет, а сломав по приказу, получает то же, что игрок киркой.</li>
 *   <li>Стадия предмета: природный (naturalItems и лут мира) — 1; есть в знаниях — самая ранняя стадия этих знаний;
 *   иначе {@link ItemStages#stageOf}. Выше стадии сервера — замена из {@code companion.lootReplacements}.</li>
 * </ul>
 * Номера в «09 Тесты» нет — BoryaLootGameTests; в форке — VlvGameTests.lootByStage.
 */
public final class BoryaLoot {
    private BoryaLoot() {}

    private static final String API = "local.borya.BoryaApi";

    /** Старт сервера: поставить хуки в форк кота. Без форка (или старый jar без хуков) — молча. */
    public static void install() {
        if (!net.neoforged.fml.ModList.get().isLoaded(BoryaBridge.MOD_ID)) return;
        try {
            Class<?> api = Class.forName(API, true, BoryaLoot.class.getClassLoader());
            Field minedAs = api.getField("minedAs"), lootItem = api.getField("lootItem");
            BiFunction<ServerLevel, BlockState, BlockState> as = BoryaLoot::minedAs;
            BiFunction<ServerLevel, ItemStack, ItemStack> item = BoryaLoot::lootItem;
            minedAs.set(null, as);
            lootItem.set(null, item);
            VivaCore.LOGGER.info("Viva Core: добыча кота проверяется стадией сервера");
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            VivaCore.LOGGER.warn("Viva Core: у кота нет хуков добычи (старый jar?) — его добыча стадией не проверяется: {}", e.toString());
        }
    }

    /** Блок, который кот «на самом деле» добывает: маска руды, закрытой стадией сервера, или сам блок. */
    public static BlockState minedAs(ServerLevel level, BlockState state) {
        if (!VivaConfig.catLootByStage()) return state;
        int stage = ServerStage.get(level.getServer());
        for (String line : VivaConfig.knowledgeOreMasks()) {
            String[] p = line.split("=");
            if (p.length != 3 || Stages.parse(p[2].trim()) <= stage) continue;
            Block ore = block(p[0]), mask = block(p[1]);
            if (ore != null && mask != null && state.is(ore)) return mask.defaultBlockState();
        }
        return state;
    }

    /** Предмет добычи: закрыт стадией сервера — замена (то же количество, не больше стака замены), иначе он сам. */
    public static ItemStack lootItem(ServerLevel level, ItemStack stack) {
        if (!VivaConfig.catLootByStage() || stack.isEmpty()) return stack;
        MinecraftServer server = level.getServer();
        int stage = ServerStage.get(server);
        if (stageOf(server, stack.getItem()) <= stage) return stack;
        Item r = replacement(server, stage, level.random.nextInt(1 << 16));
        return new ItemStack(r, Math.min(stack.getCount(), r.getDefaultMaxStackSize()));
    }

    /** Стадия предмета для добычи кота. */
    public static int stageOf(MinecraftServer server, Item item) {
        // знание важнее «природности»: в полной сборке латунь (4-я стадия) лежит в сундуках кораблей, и кот носил её с первой
        List<Knowledge> in = KnowledgeManager.index(server).about(item);
        if (!in.isEmpty()) return in.stream().mapToInt(Knowledge::stage).min().orElse(ServerStage.MIN);
        if (KnowledgeManager.natural(server).contains(item)) return ServerStage.MIN;
        return ItemStages.stageOf(item);
    }

    /** Замена по стадии: строка самой высокой стадии ≤ stage, из неё — доступные предметы; ничего — булыжник. */
    static Item replacement(MinecraftServer server, int stage, int roll) {
        String best = null;
        int bestStage = 0;
        for (String line : VivaConfig.catLootReplacements()) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            int s;
            try {
                s = Integer.parseInt(line.substring(0, eq).trim());
            } catch (NumberFormatException e) {
                continue;
            }
            if (s <= stage && s >= bestStage) {
                bestStage = s;
                best = line.substring(eq + 1);
            }
        }
        List<Item> ok = new ArrayList<>();
        if (best != null) {
            for (String id : best.split("\\|")) {
                ResourceLocation rl = ResourceLocation.tryParse(id.trim());
                if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) continue;
                Item i = BuiltInRegistries.ITEM.get(rl);
                if (stageOf(server, i) <= stage) ok.add(i);
            }
        }
        return ok.isEmpty() ? Items.COBBLESTONE : ok.get(Math.floorMod(roll, ok.size()));
    }

    @Nullable
    private static Block block(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id.trim());
        return rl != null && BuiltInRegistries.BLOCK.containsKey(rl) ? BuiltInRegistries.BLOCK.get(rl) : null;
    }
}
