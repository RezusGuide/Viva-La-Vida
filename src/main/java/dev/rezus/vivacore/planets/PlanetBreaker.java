package dev.rezus.vivacore.planets;

import com.mojang.serialization.MapCodec;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.planets.PlanetData.State;
import dev.rezus.vivacore.protection.SporeGuard;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Планетарный уничтожитель (заметка 04; запуск — решение Мыслителя, 1.01). Блок ставят на заражённой планете под открытым небом, два
 * нажатия — отсчёт; его слышат все на планете. Удар снимает долю исходной цели, но не больше предела на планету: остаток чистят
 * руками. Отсчёт хранится в {@link PlanetData} и переживает перезапуск; удар и конец отсчёта — одно действие, второй раз не засчитать.
 * Кратер берёт только породу планеты ({@link #NATURAL}) и грибницу; чужое рядом — запуск отказывает. Выключен: planets.breaker.enabled.
 */
public final class PlanetBreaker extends Block {
    private static final MapCodec<PlanetBreaker> CODEC = simpleCodec(PlanetBreaker::new);
    /** Что кратер имеет право убрать: порода, руда и растения планет. Всё прочее считаем чьей-то постройкой. */
    static final TagKey<Block> NATURAL = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "planet_breaker_destroys"));
    /** Второе нажатие — запуск, если прошло не больше стольких тиков. */
    private static final int CONFIRM = 100;

    public static final DeferredBlock<PlanetBreaker> BLOCK = VivaRegistries.BLOCKS.register("planet_breaker",
            () -> new PlanetBreaker(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5f, 1200f).sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(s -> 7).noOcclusion().pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> ITEM = VivaRegistries.ITEMS.registerSimpleBlockItem(BLOCK);

    public static void init() {}

    private PlanetBreaker(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    /** Подсказка строки не переносит, поэтому каждое предложение — своей строкой. */
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        for (String line : Component.translatable(getDescriptionId() + ".desc").getString().split("\n")) lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
    }

    // ---------------------------------------------------------------- поставить и запустить

    /** Не на своём месте не ставится: Земля, рай, чистая или закрытая планета. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return defaultBlockState();
        Component why = foreign(level);
        if (why == null) return defaultBlockState();
        if (context.getPlayer() != null) context.getPlayer().sendSystemMessage(why);
        return null;
    }

    @Nullable
    private static UUID asked;
    private static long askedAt, askedWhere;

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(world instanceof ServerLevel level) || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        Component why = refusal(level, pos);
        if (why != null) {
            p.sendSystemMessage(why);
            return InteractionResult.CONSUME;
        }
        long now = level.getGameTime();
        if (!p.getUUID().equals(asked) || askedWhere != pos.asLong() || now - askedAt > CONFIRM || now < askedAt) {
            asked = p.getUUID();
            askedAt = now;
            askedWhere = pos.asLong();
            p.sendSystemMessage(key("confirm", VivaConfig.breakerSeconds()).withStyle(ChatFormatting.YELLOW));
            return InteractionResult.CONSUME;
        }
        asked = null;
        start(level, Planets.of(level), pos, p.getUUID());
        return InteractionResult.CONSUME;
    }

    static MutableComponent key(String key, Object... args) {
        return Component.translatable("vivacore.planets.breaker." + key, args);
    }

    private static Component no(String key, Object... args) {
        return key(key, args).withStyle(ChatFormatting.RED);
    }

    /** Измерение не то или настройка выключена; null — можно. */
    @Nullable
    static Component foreign(ServerLevel level) {
        if (!VivaConfig.breakerEnabled() || !Planets.enabled()) return no("off");
        Planet planet = Planets.of(level);
        if (planet == null || !Planets.reachable(level.dimension())) return no("place");
        return Planets.clean(level.getServer(), planet) ? no("clean") : null;
    }

    /** Почему нельзя запустить; null — можно. */
    @Nullable
    static Component refusal(ServerLevel level, BlockPos pos) {
        Component why = foreign(level);
        if (why != null) return why;
        State s = Planets.state(level.getServer(), Planets.of(level));
        if (s.breaker != null) return no("busy");
        if ((s.strikes + 1) * VivaConfig.breakerStrike() > VivaConfig.breakerLimit() + 1e-6) return no("limit", (int) Math.round(VivaConfig.breakerLimit()));
        if (!level.canSeeSky(pos.above())) return no("sky");
        Component near = neighbour(level, pos);
        return near == null ? null : no("near", near, VivaConfig.breakerClear());
    }

    /** Чья-то постройка, станция или ракета рядом; null — вокруг одна планета. */
    @Nullable
    static Component neighbour(ServerLevel level, BlockPos pos) {
        int r = VivaConfig.breakerClear();
        for (Entity e : level.getEntities((Entity) null, new AABB(pos).inflate(r, r * 2, r), PlanetBreaker::craft)) return e.getType().getDescription();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-r, -r / 2, -r), pos.offset(r, r, r))) {
            if (p.equals(pos) || p.distSqr(pos) > r * r) continue;
            BlockState state = level.getBlockState(p);
            if (!state.isAir() && state.getDestroySpeed(level, p) >= 0 && !natural(state)) return state.getBlock().getName();
        }
        return null;
    }

    /** Собранная ракета или другая машина Create: это сущность, а не блоки. */
    private static boolean craft(Entity e) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
        return id.startsWith("northstar:") && id.contains("rocket") || id.startsWith("create:") && id.contains("contraption");
    }

    static boolean natural(BlockState state) {
        return !state.hasBlockEntity() && (state.is(NATURAL) || state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock
                || SporeGuard.isSporeBlock(state));
    }

    // ---------------------------------------------------------------- отсчёт

    static void start(ServerLevel level, Planet planet, BlockPos pos, UUID who) {
        State s = Planets.state(level.getServer(), planet);
        s.breaker = pos.immutable();
        s.breakerLeft = VivaConfig.breakerSeconds();
        s.breakerBy = who;
        PlanetData.get(level.getServer()).setDirty();
        VivaCore.LOGGER.info("Viva Core: {} — уничтожитель запущен у {}", planet.id(), pos.toShortString());
        for (ServerPlayer p : level.players()) p.sendSystemMessage(key("start", s.breakerLeft).withStyle(ChatFormatting.RED));
    }

    /** Раз в секунду, даже если на планете никого: отсчёт идёт и после отлёта. */
    static void second(ServerLevel level, Planet planet, State s) {
        if (s.breaker == null) return;
        BlockPos pos = s.breaker;
        boolean last = --s.breakerLeft <= 0;
        if (last) level.getChunk(pos);
        if (s.clean || !VivaConfig.breakerEnabled() || level.isLoaded(pos) && !level.getBlockState(pos).is(BLOCK.get())) {
            end(level, s);
            for (ServerPlayer p : level.players()) p.sendSystemMessage(key("cancelled").withStyle(ChatFormatting.YELLOW));
            return;
        }
        PlanetData.get(level.getServer()).setDirty();
        if (last) {
            strike(level, planet, s, pos);
            return;
        }
        boolean soon = s.breakerLeft <= 10;
        for (ServerPlayer p : level.players()) {
            int far = (int) Math.sqrt(p.blockPosition().distSqr(pos));
            p.displayClientMessage(key("count", s.breakerLeft, far).withStyle(soon ? ChatFormatting.RED : ChatFormatting.YELLOW), true);
            if (soon || s.breakerLeft % 5 == 0) hear(p, SoundEvents.NOTE_BLOCK_BELL.value(), 1f, soon ? 1.6f : 1f);
        }
    }

    private static void hear(ServerPlayer p, SoundEvent sound, float volume, float pitch) {
        p.playNotifySound(sound, SoundSource.BLOCKS, volume, pitch);
    }

    private static void end(ServerLevel level, State s) {
        s.breaker = null;
        s.breakerBy = null;
        s.breakerLeft = 0;
        PlanetData.get(level.getServer()).setDirty();
    }

    // ---------------------------------------------------------------- удар

    private static void strike(ServerLevel level, Planet planet, State s, BlockPos pos) {
        MinecraftServer server = level.getServer();
        ServerPlayer by = s.breakerBy == null ? null : server.getPlayerList().getPlayer(s.breakerBy);
        end(level, s);
        s.strikes++;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        int gone = crater(level, pos);
        double r = VivaConfig.breakerRadius();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(r + 6), e -> !e.isSpectator())) {
            double far = Math.sqrt(e.blockPosition().distSqr(pos));
            if (far <= r + 6) e.hurt(level.damageSources().explosion(null, null), (float) (100 * (1 - far / (r + 7))));
        }
        for (ServerPlayer p : level.players()) {
            level.sendParticles(p, ParticleTypes.EXPLOSION_EMITTER, true, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 12, r / 3, 2, r / 3, 0);
            level.sendParticles(p, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5, 150, r / 3, 6, r / 3, 0.02);
            hear(p, SoundEvents.GENERIC_EXPLODE.value(), 4f, 0.5f);
        }
        List<ServerPlayer> who = new ArrayList<>(level.players().stream().filter(p -> !p.isSpectator()).toList());
        if (by != null && !who.contains(by)) who.add(by);
        Planets.score(server, planet, planet.goal() * VivaConfig.breakerStrike() / 100, who);
        VivaCore.LOGGER.info("Viva Core: {} — удар уничтожителя {}, убрано блоков {}", planet.id(), s.strikes, gone);
        server.getPlayerList().broadcastSystemMessage(key("strike", planet.title(), Planets.percent(Planets.infection(server, planet))), false);
    }

    /** Чаша в породе. Соседей не будим: иначе песок и жидкости вокруг посыплются разом. */
    static int crater(ServerLevel level, BlockPos pos) {
        int r = VivaConfig.breakerRadius(), n = 0;
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            double k = 1 - (double) (dx * dx + dz * dz) / (r * r);
            if (k <= 0) continue;
            for (int y = r / 2; y >= -Math.round(VivaConfig.breakerDepth() * Math.sqrt(k)); y--) {
                BlockPos p = pos.offset(dx, y, dz);
                BlockState state = level.getBlockState(p);
                if (state.isAir() || state.getDestroySpeed(level, p) < 0 && state.getFluidState().isEmpty() || !natural(state)) continue;
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                n++;
            }
        }
        return n;
    }
}
