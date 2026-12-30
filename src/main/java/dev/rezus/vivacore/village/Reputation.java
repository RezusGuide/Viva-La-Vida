package dev.rezus.vivacore.village;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.compat.BoryaBridge;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Репутация игрока в деревне фелинов (проверка Батыра 21.12, п. 7; «ИТОГ 06:00» и дополнение 06:02). Шкала 0–100, старт 50.
 * <ul>
 * <li>Блоки в размеченных зданиях и на дорожках, стоявшие до начала записи, — деревенские: сломал любой — минус, кроме мягкой
 * земли и растений (reputation.nature). Поставленные игроком в деревне — его: сам сломал — ничего, чужой — минус.
 * Остальное в деревне — природа.</li>
 * <li>Подарок — блок, засчитанный заказу «поставь» ({@link dev.rezus.vivacore.orders.Order.Type#PLACE}). Свой можно перенести:
 * за reputation.giftMoveMinutes поставить такой же в деревне, иначе минус и обиженный кот. Чужой подарок сломал — минус.</li>
 * <li>Удар по коту в деревне — минус; по старосте и жителям — больше ({@link VillageCats}).</li>
 * <li>Плюс: заказы, угощение старосте, сам собой раз в игровой день до reputation.dailyCap.</li>
 * </ul>
 * Уровни и что они значат — {@link Level}. Номера в «09 Тесты» нет — {@code ReputationGameTests}.
 */
public final class Reputation {
    private Reputation() {}

    /** От худшего к лучшему. */
    public enum Level {
        OUTCAST, STRANGER, COLD, OWN, FRIEND;

        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static void register(IEventBus bus) {
        bus.addListener(Reputation::onBreak);
        bus.addListener(Reputation::onPlace);
        bus.addListener(Reputation::onTick);
        bus.addListener((ServerTickEvent.Post e) -> drawShows(e.getServer()));
        bus.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> SHOWS.clear());
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) sync(p, 0);
        });
        VillageCats.register(bus);
        Magic.register(bus);
    }

    public static boolean enabled() {
        return VivaConfig.REPUTATION_ENABLED.get();
    }

    // ---------------------------------------------------------------- значение и уровень

    public static int get(ServerPlayer p) {
        return get(p.server, p.getUUID());
    }

    /** С ежедневным плюсом за прошедшие дни (до reputation.dailyCap). */
    public static int get(MinecraftServer server, UUID id) {
        ReputationData d = ReputationData.get(server);
        int v = d.value.getOrDefault(id, VivaConfig.REPUTATION_START.get());
        long today = today(server);
        Long last = d.day.get(id);
        if (last == null || today > last) {
            int cap = VivaConfig.REPUTATION_DAILY_CAP.get();
            Long until = d.frozen.get(id); // дни заморозки после кражи из банка не считаются, даже если игрока не было
            long from = last == null ? today : until == null ? last : Math.max(last, until);
            if (v < cap && today > from) v = (int) Math.min(cap, v + (today - from) * VivaConfig.REPUTATION_DAILY.get());
            d.value.put(id, v);
            d.day.put(id, today);
            d.setDirty();
        }
        return v;
    }

    public static Level level(int v) {
        List<? extends Integer> t = VivaConfig.REPUTATION_LEVELS.get();
        Level[] up = {Level.FRIEND, Level.OWN, Level.COLD, Level.STRANGER};
        for (int i = 0; i < up.length && i < t.size(); i++) if (v >= t.get(i)) return up[i];
        return Level.OUTCAST;
    }

    public static Level level(ServerPlayer p) {
        return enabled() ? level(get(p)) : Level.OWN;
    }

    /** Изменить и показать игроку (значок слева вверху). reason — для журнала сервера. */
    public static void add(ServerPlayer p, int delta, String reason) {
        if (!enabled() || delta == 0) return;
        int frozen = delta > 0 ? frozenDays(p.server, p.getUUID()) : 0;
        if (frozen > 0) { // после кражи из банка не растёт
            p.displayClientMessage(Component.translatable("vivacore.reputation.frozen", frozen), true);
            return;
        }
        int was = get(p);
        int now = set(p.server, p.getUUID(), was + delta);
        if (now == was) return;
        dev.rezus.vivacore.VivaCore.LOGGER.debug("Viva Core: репутация {} {} → {} ({})", p.getGameProfile().getName(), was, now, reason);
        sync(p, now - was);
        if (level(was) != level(now)) {
            p.sendSystemMessage(Component.translatable("vivacore.reputation.level", Component.translatable("vivacore.reputation.name." + level(now).key())));
        }
    }

    /** Сколько ещё дней репутация не растёт (кража из банка); 0 — растёт. */
    public static int frozenDays(MinecraftServer server, UUID id) {
        Long until = ReputationData.get(server).frozen.get(id);
        return until == null ? 0 : (int) Math.max(0, until - today(server));
    }

    /** Не расти столько игровых дней; сегодняшний — первый из них. */
    public static void freeze(MinecraftServer server, UUID id, int days) {
        ReputationData d = ReputationData.get(server);
        d.frozen.merge(id, today(server) + days, Math::max);
        d.setDirty();
    }

    /** Без показа: для офлайн-игрока и команд. Вернёт новое значение. */
    public static int set(MinecraftServer server, UUID id, int v) {
        ReputationData d = ReputationData.get(server);
        get(server, id); // день начислен
        int now = Math.clamp(v, 0, VivaConfig.REPUTATION_MAX.get());
        d.value.put(id, now);
        if (level(now) == Level.OUTCAST) d.magicBlocked.add(id);
        else if (now >= VivaConfig.REPUTATION_MAGIC_RESTORE.get()) d.magicBlocked.remove(id);
        d.setDirty();
        return now;
    }

    static void sync(ServerPlayer p, int delta) {
        if (!enabled()) return;
        VillageNetwork.reputation(p, get(p), delta, ReputationData.get(p.server).magicBlocked.contains(p.getUUID()));
    }

    static long today(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }

    // ---------------------------------------------------------------- что значит уровень

    /** Множитель цены лавки; у «Изгоя» лавка закрыта ({@link #shopClosed}). */
    public static double price(ServerPlayer p) {
        List<? extends Double> f = VivaConfig.REPUTATION_PRICES.get();
        int i = switch (level(p)) {
            case FRIEND -> 0;
            case OWN, OUTCAST -> 1;
            case COLD -> 2;
            case STRANGER -> 3;
        };
        return i < f.size() ? f.get(i) : 1.0;
    }

    public static boolean shopClosed(ServerPlayer p) {
        return level(p) == Level.OUTCAST;
    }

    /** «Чужак»: лавка продаёт ему только сырьё из reputation.strangerItems. */
    public static boolean shopAllows(ServerPlayer p, ResourceLocation item, boolean sell) {
        Level l = level(p);
        if (l == Level.OUTCAST) return false;
        return l != Level.STRANGER || sell && VivaConfig.REPUTATION_STRANGER_ITEMS.get().contains(item.toString());
    }

    /** Сколько заказов дня игрок видит: «Холодно» — на один меньше, «Чужак» и «Изгой» — ни одного. */
    public static int orders(ServerPlayer p, int all) {
        return switch (level(p)) {
            case COLD -> Math.max(0, all - 1);
            case STRANGER, OUTCAST -> 0;
            default -> all;
        };
    }

    /** «Чужак» и «Изгой» возрождаются у капсулы, а не в деревне. */
    public static boolean respawnsInVillage(ServerPlayer p) {
        return level(p).ordinal() > Level.STRANGER.ordinal();
    }

    public static boolean elderSilent(ServerPlayer p) {
        return level(p) == Level.OUTCAST;
    }

    /** «Дружба — это магия» работает. Сервер — по данным мира, клиент — по присланному ({@code ReputationHud}). */
    public static boolean magicAllowed(Player p) {
        if (!enabled()) return true;
        if (p instanceof ServerPlayer sp) {
            get(sp);
            return !ReputationData.get(sp.server).magicBlocked.contains(sp.getUUID());
        }
        return !dev.rezus.vivacore.client.ClientReputationState.magicBlocked();
    }

    // ---------------------------------------------------------------- блоки

    static boolean zone(net.minecraft.world.level.LevelAccessor level, BlockPos pos) {
        return level instanceof ServerLevel l && l.dimension() == net.minecraft.world.level.Level.OVERWORLD
                && Village.near(l.getServer(), net.minecraft.core.GlobalPos.of(l.dimension(), pos), 0);
    }

    static boolean ignored(Player p) {
        return p == null || p instanceof net.neoforged.neoforge.common.util.FakePlayer || p.isSpectator()
                || dev.rezus.vivacore.builder.Builder.is(p)
                || p.isCreative() && VivaConfig.REPUTATION_IGNORE_CREATIVE.get();
    }

    static boolean nature(BlockState s) {
        return s.isAir() || listed(VivaConfig.REPUTATION_NATURE.get(), s);
    }

    /** Блок из списка конфига: id или #тег. */
    private static boolean listed(List<? extends String> list, BlockState s) {
        for (String n : list) {
            if (n.startsWith("#")) {
                ResourceLocation t = ResourceLocation.tryParse(n.substring(1));
                if (t != null && s.is(TagKey.create(Registries.BLOCK, t))) return true;
            } else if (BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString().equals(n)) return true;
        }
        return false;
    }

    /** Блок деревни: в здании (кроме природы) или на дорожке. Поставленное игроками сюда не входит — его смотрят раньше. */
    static boolean villageBlock(ReputationData d, BlockPos pos, BlockState s) {
        if (d.paths.contains(pos.asLong())) return true;
        if (nature(s)) return false;
        for (List<BoundingBox> boxes : d.buildings.values()) for (BoundingBox b : boxes) if (b.isInside(pos)) return true;
        return false;
    }

    /** Вторая половина кровати или двери: у неё та же запись. */
    @Nullable
    static BlockPos other(BlockPos pos, BlockState s) {
        if (s.getBlock() instanceof BedBlock) return pos.relative(BedBlock.getConnectedDirection(s));
        if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
        }
        return null;
    }

    static String id(BlockState s) {
        return BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
    }

    static void onBreak(BlockEvent.BreakEvent e) {
        if (!enabled() || !(e.getPlayer() instanceof ServerPlayer p) || !zone(e.getLevel(), e.getPos())) return;
        broken(p, e.getPos(), e.getState());
    }

    /** Кто из игроков поставил блок в деревне; null — не игрок (праздник пишет пустой UUID), или деревня этого не видела. */
    @Nullable
    public static UUID placer(ServerLevel level, BlockPos pos) {
        if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return null;
        UUID who = ReputationData.get(level.getServer()).placed.get(pos.asLong());
        return net.minecraft.Util.NIL_UUID.equals(who) ? null : who;
    }

    /** Игрок сломал блок в деревне. */
    static void broken(ServerPlayer p, BlockPos pos, BlockState s) {
        ReputationData d = ReputationData.get(p.server);
        long key = pos.asLong();
        UUID placer = d.placed.remove(key);
        ReputationData.Gift gift = d.gifts.remove(key);
        boolean path = d.paths.remove(key);
        BlockPos o = other(pos, s);
        if (o != null) {
            d.placed.remove(o.asLong());
            d.gifts.remove(o.asLong());
        }
        d.setDirty();
        if (ignored(p) || Builds.site(p.server, pos)) return; // участок стройки (Р1): ломают без штрафа, и своё, и чужое
        UUID me = p.getUUID();
        boolean own = Growth.own(p.server, me, pos, 0); // дом по свидетельству (Р6): жильцы ломают в нём и блоки друг друга
        if (gift != null) {
            if (gift.owner().equals(me)) {
                int min = VivaConfig.REPUTATION_GIFT_MOVE_MINUTES.get();
                d.moving.add(new ReputationData.Moving(me, gift.block(), p.serverLevel().getGameTime() + min * 1200L));
                p.displayClientMessage(Component.translatable("vivacore.reputation.gift.moving", min), true);
            } else if (!own) {
                add(p, -VivaConfig.REPUTATION_BREAK_GIFT.get(), "чужой подарок");
            }
        } else if (placer != null) {
            boolean yard = !own && Growth.housemates(p.server, me, placer) && Growth.own(p.server, me, pos, Growth.strip()); // свой двор
            if (!placer.equals(me) && !own && !yard) add(p, -VivaConfig.REPUTATION_BREAK_OTHERS.get(), "чужой блок");
        } else if (dev.rezus.vivacore.village.npc.Theft.broke(p, pos, s)) { // непустой сундук деревни: это кража, а не блок
        } else if ((path || villageBlock(d, pos, s)) && !Builds.graced(p, pos)) {
            add(p, -VivaConfig.REPUTATION_BREAK_VILLAGE.get(), "блок деревни");
        }
    }

    static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!enabled() || !(e.getEntity() instanceof ServerPlayer p) || !zone(e.getLevel(), e.getPos())) return;
        List<BlockSnapshot> parts = e instanceof BlockEvent.EntityMultiPlaceEvent m ? m.getReplacedBlockSnapshots() : List.of(e.getBlockSnapshot());
        placed(p, e.getPos(), e.getPlacedBlock(), parts.stream().map(BlockSnapshot::getPos).toList());
    }

    /** Игрок поставил блок в деревне: он его; если это переносимый подарок — снова подарок; если идёт заказ «поставь» — подарок. */
    static void placed(ServerPlayer p, BlockPos pos, BlockState s, List<BlockPos> parts) {
        ReputationData d = ReputationData.get(p.server);
        if (Builds.built(p.server, pos)) { // на участке — за поставившим до печати: отменят стройку, и своё можно забрать. Печать оставит за ним сундуки
            for (BlockPos part : parts) d.placed.put(part.asLong(), p.getUUID());
            d.setDirty();
            return;
        }
        String block = id(s);
        ReputationData.Gift gift = null;
        long now = p.serverLevel().getGameTime();
        for (var it = d.moving.iterator(); it.hasNext(); ) {
            ReputationData.Moving m = it.next();
            if (m.owner().equals(p.getUUID()) && m.block().equals(block) && m.deadline() >= now) {
                it.remove();
                gift = new ReputationData.Gift(p.getUUID(), block);
                p.displayClientMessage(Component.translatable("vivacore.reputation.gift.moved"), true);
                break;
            }
        }
        if (gift == null && dev.rezus.vivacore.orders.Orders.placed(p, s)) gift = new ReputationData.Gift(p.getUUID(), block);
        for (BlockPos part : parts) {
            d.placed.put(part.asLong(), p.getUUID());
            if (gift != null) d.gifts.put(part.asLong(), gift);
        }
        d.setDirty();
    }

    // ---------------------------------------------------------------- раз в секунду

    private static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (!enabled() || server.getTickCount() % 20 != 0) return;
        checkGifts(server, server.overworld().getGameTime());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) visit(p);
    }

    /** Не успел поставить свой подарок обратно — минус и обиженный кот. */
    static void checkGifts(MinecraftServer server, long now) {
        ReputationData d = ReputationData.get(server);
        for (var it = d.moving.iterator(); it.hasNext(); ) {
            ReputationData.Moving m = it.next();
            if (m.deadline() >= now) continue;
            it.remove();
            d.setDirty();
            ServerPlayer p = server.getPlayerList().getPlayer(m.owner());
            if (p != null) {
                add(p, -VivaConfig.REPUTATION_GIFT_LOST.get(), "подарок не вернул");
                BoryaBridge.say(p, Component.translatable("vivacore.reputation.cat.offended"));
            } else {
                set(server, m.owner(), get(server, m.owner()) - VivaConfig.REPUTATION_GIFT_LOST.get());
            }
        }
    }

    /** Игрок у деревни: молния «Изгою», ворчание и подарки — не чаще раза в игровой день. */
    static void visit(ServerPlayer p) {
        if (p.level().dimension() != net.minecraft.world.level.Level.OVERWORLD || ignored(p)) return;
        MinecraftServer server = p.server;
        var at = net.minecraft.core.GlobalPos.of(p.level().dimension(), p.blockPosition());
        Level l = level(p);
        ReputationData d = ReputationData.get(server);
        long today = today(server);
        if (l == Level.OUTCAST && Village.near(server, at, VivaConfig.REPUTATION_LIGHTNING_MARGIN.get(), false)) {
            Long last = d.lightning.get(p.getUUID());
            if (last == null || today - last >= VivaConfig.REPUTATION_LIGHTNING_DAYS.get()) {
                d.lightning.put(p.getUUID(), today);
                d.setDirty();
                strike(p);
            }
        }
        if (!Village.near(server, at, 0)) return;
        Long seen = d.visit.get(p.getUUID());
        if (seen != null && seen == today) return;
        d.visit.put(p.getUUID(), today);
        d.setDirty();
        switch (l) {
            case FRIEND -> {
                if (p.getRandom().nextDouble() < VivaConfig.REPUTATION_FRIEND_GIFT_CHANCE.get()) gift(p);
            }
            case COLD -> BoryaBridge.say(p, Component.translatable("vivacore.reputation.cat.grumble"));
            case STRANGER -> BoryaBridge.say(p, Component.translatable("vivacore.reputation.cat.flee"));
            default -> {}
        }
    }

    /** Молния без огня: только вид и немного урона. */
    static void strike(ServerPlayer p) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(p.serverLevel());
        if (bolt == null) return;
        bolt.moveTo(p.getX(), p.getY(), p.getZ());
        bolt.setVisualOnly(true);
        p.serverLevel().addFreshEntity(bolt);
        p.hurt(p.damageSources().lightningBolt(), VivaConfig.REPUTATION_LIGHTNING_DAMAGE.get().floatValue());
        p.displayClientMessage(Component.translatable("vivacore.reputation.lightning"), true);
    }

    private static void gift(ServerPlayer p) {
        List<? extends String> list = VivaConfig.REPUTATION_FRIEND_GIFTS.get();
        if (list.isEmpty()) return;
        String[] g = list.get(p.getRandom().nextInt(list.size())).split("\\|");
        ResourceLocation id = ResourceLocation.tryParse(g[0].trim());
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return;
        int n = g.length > 1 ? Integer.parseInt(g[1].trim()) : 1;
        ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(id), n);
        Component name = s.getHoverName();
        if (!p.getInventory().add(s)) p.drop(s, false);
        p.sendSystemMessage(Component.translatable("vivacore.reputation.friend_gift", n, name));
    }

    // ---------------------------------------------------------------- плюсы

    /** Сдан заказ (обычный, срочный, подарок деревне): плюс, но не больше reputation.orderPerDay в игровой день — сверх заказ засчитан и оплачен. */
    public static void orderDone(ServerPlayer p) {
        int plus = VivaConfig.REPUTATION_ORDER.get(), cap = VivaConfig.REPUTATION_ORDER_PER_DAY.get();
        if (cap > 0 && enabled()) {
            ReputationData d = ReputationData.get(p.server);
            long today = today(p.server);
            if (!Long.valueOf(today).equals(d.orderDay.get(p.getUUID()))) {
                d.orderDay.put(p.getUUID(), today);
                d.orderPoints.remove(p.getUUID());
            }
            int got = d.orderPoints.getOrDefault(p.getUUID(), 0);
            plus = Math.min(plus, cap - got);
            if (plus <= 0) return;
            d.orderPoints.put(p.getUUID(), got + plus);
            d.setDirty();
        }
        add(p, plus, "заказ");
    }

    /** Угощение старосте (рыба из reputation.elderGifts). true — в руке угощение, разговор не открывать. */
    public static boolean elderGift(ServerPlayer p, ItemStack stack) {
        if (!enabled() || stack.isEmpty() || !VivaConfig.REPUTATION_ELDER_GIFTS.get().contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())) {
            return false;
        }
        ReputationData d = ReputationData.get(p.server);
        long today = today(p.server);
        if (!Long.valueOf(today).equals(d.fishDay.get(p.getUUID()))) {
            d.fishDay.put(p.getUUID(), today);
            d.fishCount.remove(p.getUUID());
        }
        int n = d.fishCount.getOrDefault(p.getUUID(), 0);
        if (n >= VivaConfig.REPUTATION_ELDER_GIFTS_PER_DAY.get()) {
            p.displayClientMessage(Component.translatable("vivacore.reputation.elder_full"), true);
            return true;
        }
        if (!p.isCreative()) stack.shrink(1);
        d.fishCount.put(p.getUUID(), n + 1);
        d.setDirty();
        p.sendSystemMessage(Component.translatable("vivacore.reputation.elder_thanks"));
        add(p, VivaConfig.REPUTATION_ELDER_GIFT.get(), "угощение старосте");
        return true;
    }

    // ---------------------------------------------------------------- разметка (команды)

    static void building(MinecraftServer server, String name, BoundingBox box) {
        ReputationData d = ReputationData.get(server);
        d.buildings.computeIfAbsent(name, k -> new java.util.ArrayList<>()).add(box);
        d.setDirty();
    }

    /**
     * Отмеченная дорожка. total — блоков в ней, added — из них новых, blocks — где они, full — упёрлись в
     * {@code reputation.pathMax}.
     */
    record Path(int total, int added, List<BlockPos> blocks, boolean full) {}

    /** Блок дорожки: из одного набора {@code reputation.pathBlocks} — гравий и гравийный кирпич идут вперемешку. */
    static boolean pathBlock(BlockState s) {
        return !s.isAir() && listed(VivaConfig.REPUTATION_PATH_BLOCKS.get(), s);
    }

    /**
     * Дорожка: все блоки набора, связанные с from по любому из 26 соседей (диагонали, ступени, склоны), в зоне деревни.
     * null — from не блок дорожки или вне деревни. Чанки в зоне подгружаются: дорожка берётся целиком, а не до края прогрузки.
     */
    @Nullable
    static Path path(ServerLevel level, BlockPos from) {
        if (!zone(level, from) || !pathBlock(level.getBlockState(from))) return null;
        int max = VivaConfig.REPUTATION_PATH_MAX.get();
        List<BlockPos> all = connected(from, max + 1, at -> zone(level, at) && pathBlock(level.getBlockState(at)));
        boolean full = all.size() > max;
        if (full) all = all.subList(0, max);
        ReputationData d = ReputationData.get(level.getServer());
        int added = 0;
        for (BlockPos at : all) if (d.paths.add(at.asLong())) added++;
        d.setDirty();
        return new Path(all.size(), added, List.copyOf(all), full);
    }

    /** Снять отметку с дорожки, к которой принадлежит from: все связанные отмеченные блоки. Вернёт, сколько снято. */
    static int unpath(MinecraftServer server, BlockPos from) {
        ReputationData d = ReputationData.get(server);
        if (!d.paths.contains(from.asLong())) return 0;
        List<BlockPos> all = connected(from, Integer.MAX_VALUE, at -> d.paths.contains(at.asLong()));
        for (BlockPos at : all) d.paths.remove(at.asLong());
        d.setDirty();
        return all.size();
    }

    private static List<BlockPos> connected(BlockPos from, int max, java.util.function.Predicate<BlockPos> fits) {
        List<BlockPos> out = new java.util.ArrayList<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>(List.of(from.immutable()));
        LongOpenHashSet seen = new LongOpenHashSet(new long[]{from.asLong()});
        while (!queue.isEmpty() && out.size() < max) {
            BlockPos at = queue.poll();
            out.add(at);
            for (BlockPos next : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (seen.add(next.asLong()) && fits.test(next)) queue.add(next.immutable());
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- частицы над отмеченной дорожкой

    private static final int SHOW_SECONDS = 10, SHOW_RANGE = 64;

    private record Show(List<BlockPos> blocks, int until) {}

    private static final Map<UUID, Show> SHOWS = new java.util.HashMap<>();

    /** Показать оператору, что захватилось: частицы над верхними блоками 10 с, видит только он. */
    static void show(ServerPlayer p, Path path) {
        java.util.Set<BlockPos> all = new java.util.HashSet<>(path.blocks());
        List<BlockPos> top = path.blocks().stream().filter(b -> !all.contains(b.above())).toList();
        SHOWS.put(p.getUUID(), new Show(top, p.server.getTickCount() + SHOW_SECONDS * 20));
    }

    private static void drawShows(MinecraftServer server) {
        if (SHOWS.isEmpty() || server.getTickCount() % 10 != 0) return;
        SHOWS.entrySet().removeIf(e -> {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || server.getTickCount() > e.getValue().until()) return true;
            for (BlockPos b : e.getValue().blocks()) {
                if (!b.closerToCenterThan(p.position(), SHOW_RANGE)) continue;
                p.serverLevel().sendParticles(p, net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, true,
                        b.getX() + 0.5, b.getY() + 1.2, b.getZ() + 0.5, 1, 0.15, 0.05, 0.15, 0);
            }
            return false;
        });
    }
}
