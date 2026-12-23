package dev.rezus.vivacore.knowledge;

import com.mojang.serialization.MapCodec;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.knowledge.item.KnowledgePageItem;
import dev.rezus.vivacore.stage.ServerStage;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Страницы знаний для бойца и разведчика (задача 23, п. 2; заметка 20, п. 1.2): боссы и сильные мобы — по таблице
 * {@code knowledge.pages.mobs}, сундуки построек — лут-модификатором {@code vivacore:knowledge_pages} по таблице
 * {@code knowledge.pages.chests}. Знание — случайное из тех, что этот игрок ещё не изучил: сначала текущей стадии сервера,
 * потом прошлых. Периодических проверок нет. Номеров в «09 Тесты» нет — {@code KnowledgePagesGameTests}.
 */
public final class KnowledgePages {
    private KnowledgePages() {}

    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, VivaCore.MOD_ID);

    public static void register(IEventBus modBus, IEventBus gameBus) {
        MODIFIERS.register("knowledge_pages", () -> Chests.CODEC);
        MODIFIERS.register(modBus);
        gameBus.addListener(KnowledgePages::onDeath);
    }

    /** Строка таблицы мобов «id|шанс|страниц|не меньше здоровья». */
    record Mob(ResourceLocation type, double chance, int pages, double minHealth) {
        @Nullable
        static Mob parse(String line) {
            String[] p = line.split("\\|");
            ResourceLocation id = ResourceLocation.tryParse(p[0].trim());
            if (id == null || p.length < 2) return null;
            try {
                return new Mob(id, Double.parseDouble(p[1].trim()), p.length > 2 ? Integer.parseInt(p[2].trim()) : 1,
                        p.length > 3 ? Double.parseDouble(p[3].trim()) : 0);
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    @Nullable
    static Mob mob(ResourceLocation type) {
        for (String line : VivaConfig.pageMobs()) {
            Mob m = Mob.parse(line);
            if (m != null && m.type().equals(type)) return m;
        }
        return null;
    }

    /** Шанс страницы в сундуке с такой таблицей добычи: строка «начало id|шанс», первая подходящая. */
    static double chestChance(ResourceLocation table) {
        String id = table.toString();
        for (String line : VivaConfig.pageChests()) {
            int bar = line.indexOf('|');
            if (bar < 0 || !id.startsWith(line.substring(0, bar).trim())) continue;
            try {
                return Double.parseDouble(line.substring(bar + 1).trim());
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return 0;
    }

    /** Что положить на страницу для игрока: не изученное им, текущей стадии; всё знает — прошлых. null — нечего. */
    @Nullable
    static Knowledge pick(MinecraftServer server, @Nullable UUID player, RandomSource random, Set<String> except) {
        KnowledgeIndex index = KnowledgeManager.index(server);
        // что уже ждёт в очереди цепочки, на страницу не кладём: она пропала бы зря
        var online = player == null ? null : server.getPlayerList().getPlayer(player);
        KnowledgeQueue queue = online == null ? new KnowledgeQueue() : online.getData(dev.rezus.vivacore.VivaRegistries.KNOWLEDGE_QUEUE);
        for (int stage = ServerStage.get(server); stage >= ServerStage.MIN; stage--) {
            List<Knowledge> left = new ArrayList<>();
            for (Knowledge k : index.skillsOf(stage)) { // встречи приходят взглядом, подвиги — делом
                if (!k.elderOnly() && !except.contains(k.id()) && !queue.has(k.id()) && (player == null || !KnowledgeManager.knows(player, k))) left.add(k);
            }
            if (!left.isEmpty()) return left.get(random.nextInt(left.size()));
        }
        return null;
    }

    /** Страница для игрока: чего он ещё не знает и чего нет среди страниц в его сумке. Пусто — нечего дать. */
    public static ItemStack page(ServerPlayer p) {
        Set<String> have = new HashSet<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            String id = p.getInventory().getItem(i).get(dev.rezus.vivacore.VivaRegistries.KNOWLEDGE_ID);
            if (id != null) have.add(id);
        }
        Knowledge k = pick(p.server, p.getUUID(), p.getRandom(), have);
        return k == null ? ItemStack.EMPTY : KnowledgePageItem.of(k.id());
    }

    private static List<ItemStack> roll(MinecraftServer server, @Nullable UUID player, RandomSource random, int pages) {
        List<ItemStack> out = new ArrayList<>();
        Set<String> given = new HashSet<>();
        for (int i = 0; i < pages; i++) {
            Knowledge k = pick(server, player, random, given);
            if (k == null) break;
            given.add(k.id());
            out.add(KnowledgePageItem.of(k.id()));
        }
        return out;
    }

    // ---------------------------------------------------------------- боссы

    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level) || e.getEntity() instanceof net.minecraft.world.entity.player.Player) return;
        drop(level, e.getEntity(), killer(e.getEntity(), e.getSource()));
    }

    /**
     * Кто победил: игрок, хозяин его питомца, последний ударивший, иначе ближайший в 48 блоках. Машину, отключённую отменой
     * программы, никто не побеждал: ни страницы, ни заказа на охоту за неё нет.
     */
    @Nullable
    public static ServerPlayer killer(LivingEntity dead, net.minecraft.world.damagesource.DamageSource source) {
        if (dead instanceof dev.rezus.vivacore.army.OrionMachine m && m.isShutDown()) return null;
        var by = source.getEntity();
        if (by instanceof OwnableEntity pet && pet.getOwner() != null) by = pet.getOwner();
        if (!(by instanceof ServerPlayer)) by = dead.getKillCredit();
        if (by instanceof ServerPlayer p && !(p instanceof FakePlayer)) return p;
        return dead.level().getNearestPlayer(dead, 48) instanceof ServerPlayer near && !(near instanceof FakePlayer) ? near : null;
    }

    /** @return сколько страниц выпало */
    static int drop(ServerLevel level, LivingEntity dead, @Nullable ServerPlayer killer) {
        if (!VivaConfig.knowledgeEnabled() || killer == null) return 0;
        Mob m = mob(BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()));
        if (m == null || dead.getMaxHealth() < m.minHealth() || dead instanceof OwnableEntity o && o.getOwnerUUID() != null) return 0;
        if (level.random.nextDouble() >= m.chance()) return 0;
        List<ItemStack> pages = roll(level.getServer(), killer.getUUID(), level.random, m.pages());
        for (ItemStack s : pages) {
            // у ног победителя: у босса под ногами бывает лава
            ItemEntity item = new ItemEntity(level, killer.getX(), killer.getY() + 0.5, killer.getZ(), s);
            item.setDefaultPickUpDelay();
            item.setUnlimitedLifetime();
            level.addFreshEntity(item);
        }
        if (!pages.isEmpty()) killer.sendSystemMessage(Component.translatable("vivacore.knowledge.page.trophy", dead.getDisplayName()));
        return pages.size();
    }

    // ---------------------------------------------------------------- сундуки

    /** Один модификатор на все таблицы: первым делом сверяет начало id, поэтому блокам и мобам он почти ничего не стоит. */
    static final class Chests extends LootModifier {
        static final MapCodec<Chests> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, Chests::new));

        Chests(net.minecraft.world.level.storage.loot.predicates.LootItemCondition[] conditions) {
            super(conditions);
        }

        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
            if (!VivaConfig.knowledgeEnabled()) return loot;
            ResourceLocation table = ctx.getQueriedLootTableId();
            if (table == null || table.getPath().startsWith("blocks/") || table.getPath().startsWith("entities/")) return loot;
            double chance = chestChance(table);
            if (chance <= 0 || ctx.getRandom().nextDouble() >= chance) return loot;
            UUID player = ctx.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer p ? p.getUUID() : null;
            loot.addAll(roll(ctx.getLevel().getServer(), player, ctx.getRandom(), 1));
            return loot;
        }

        @Override
        public MapCodec<? extends IGlobalLootModifier> codec() {
            return CODEC;
        }
    }
}
