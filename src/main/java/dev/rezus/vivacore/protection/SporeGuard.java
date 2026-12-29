package dev.rezus.vivacore.protection;

import dev.rezus.vivacore.VivaConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Защита построек от Spore (тест 34, задача 17). Сущности Spore и Spore Inquisition (курган, опухоли, рост, снаряды,
 * «гриферы», «Гракензенкер» и т. п. — в jar Spore ~70 классов, которые сами ставят и ломают блоки, без событий
 * NeoForge) не меняют блоки в коробках построек. Найдено в полной сборке: стартовое событие Inquisition поставило курган
 * в точку спавна — в жилой отсек, и грибница разрослась по капсулам и кораблю.
 * <p>
 * Как: пока на сервере тикает такая сущность (между {@link EntityTickEvent.Pre} и {@link EntityTickEvent.Post}),
 * счётчик {@link #depth} больше нуля, и {@code LevelSetBlockMixin} отказывает {@code Level.setBlock} в коробке
 * (через setBlock идут и destroyBlock, и removeBlock). Сущности ловятся по пространству имён типа —
 * {@code protection.sporeGuardNamespaces}. Не ловится то, что Spore делает вне тика своей сущности (события смерти,
 * случайные тики блоков Spore) — но блоков Spore в коробке тогда и не появится.
 * <p>
 * Так же ловятся драконы, циклопы и тролли Ice and Fire ({@code protection.blockGuardTypes}, задача 22, п. 5):
 * {@code IafDragonDestructionManager} тоже зовёт setBlock/destroyBlock без событий, и щит их раньше не видел.
 * <p>
 * Цена: на каждый setBlock — одно сравнение статического int; проверка коробок — только во время тика сущности Spore.
 */
public final class SporeGuard {
    private SporeGuard() {}

    /** Сколько тиков сущностей Spore сейчас идёт на серверном потоке (пассажиры тикают внутри тика транспорта). */
    static int depth;
    /** Из них — именно Spore (без драконов из blockGuardTypes): к ним относится и фронт заражения (Н2). */
    static int spore;

    public static boolean active() {
        return depth > 0;
    }

    /** Отказать ли в установке блока: тикает сущность Spore, а позиция — в коробке постройки или в зоне щита. */
    public static boolean denies(Level level, BlockPos pos) {
        return depth > 0 && !level.isClientSide()
                && (SiteProtection.isProtected(level, pos) || dev.rezus.vivacore.shield.Shields.covers(level, pos));
    }

    /** То же с учётом нового блока: заражённый блок встаёт только там, где фронт уже есть ({@code Front.infects}). */
    public static boolean denies(Level level, BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (depth <= 0 || level.isClientSide()) return false;
        return denies(level, pos) || spore > 0 && isSporeBlock(state) && !finale(level) && !infects(level, pos);
    }

    /** Фронт Нексуса на Земле или живой очаг на планете. */
    private static boolean infects(Level level, BlockPos pos) {
        var planet = dev.rezus.vivacore.planets.Planets.of(level);
        return planet != null && level instanceof net.minecraft.server.level.ServerLevel l ? dev.rezus.vivacore.planets.Planets.infects(l, planet, pos)
                : dev.rezus.vivacore.zones.Front.infects(level, pos);
    }

    public static boolean isSporeBlock(net.minecraft.world.level.block.state.BlockState state) {
        return VivaConfig.protectionSporeNamespaces().contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace());
    }

    /** Измерение собственного финала Inquisition — там её правила. */
    private static boolean finale(Level level) {
        return level.dimension().location().getNamespace().equals("inqui");
    }

    public static boolean isSporeType(EntityType<?> type) {
        return VivaConfig.protectionSporeNamespaces().contains(BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace());
    }

    private static boolean counts(Entity e) {
        return !e.level().isClientSide() && (isSpore(e)
                || VivaConfig.protectionGuardTypes().contains(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString()));
    }

    /** Моб или снаряд Spore, а также падающий блок Spore: грибница бросает их обычной сущностью. */
    private static boolean isSpore(Entity e) {
        return isSporeType(e.getType()) || e instanceof net.minecraft.world.entity.item.FallingBlockEntity f && isSporeBlock(f.getBlockState());
    }

    /** Самый поздний приоритет: если тик отменят раньше нас, Post не придёт — и мы не считаем. */
    public static void onTickPre(EntityTickEvent.Pre event) {
        if (!counts(event.getEntity())) return;
        depth++;
        if (isSpore(event.getEntity())) spore++;
    }

    public static void onTickPost(EntityTickEvent.Post event) {
        if (depth <= 0 || !counts(event.getEntity())) return;
        depth--;
        if (spore > 0 && isSpore(event.getEntity())) spore--;
    }

    /** Страховка: если чей-то обработчик отменил тик после нас, счётчик не «залипнет» дольше одного тика сервера. */
    public static void onServerTick(ServerTickEvent.Pre event) {
        depth = 0;
        spore = 0;
    }

    /**
     * Замок по стадии (тест 4: «Spore закрыта до Понимания»): пока стадия сервера ниже {@code protection.sporeOpenStage},
     * сущности Spore в мир не попадают (кроме земли у самого Нексуса, Н2) — ни естественный спавн, ни спавнеры, ни {@code summon} из функций (курган и
     * апостолы стартового события Inquisition), ни сущности роста грибницы ({@code FoliageSpread}), ни уже сохранённые
     * в чанках. Минус: мобы, которых генерация мира ставит в постройки Spore, тоже отбрасываются — после открытия
     * стадии такие постройки заселяет {@link dev.rezus.vivacore.zones.Dwellers}.
     */
    public static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;
        if (refuses(level, event.getEntity(), event.loadedFromDisk())) event.setCanceled(true);
    }

    /** Стенд врагов ставит мобов где угодно. */
    public static boolean bench;

    /**
     * Не пускать ли сущность Spore в мир (Н2). До открытия — только у самого Нексуса и ничего растущего. Потом мобы ходят
     * где хотят, а растущее встаёт только внутри фронта. Прото-разум один — тот, что у Нексуса; чужих нет. После смерти
     * Нексуса новых нет, старые доживают ({@code Nexus}).
     */
    static boolean refuses(net.minecraft.server.level.ServerLevel level, Entity e, boolean saved) {
        if (!isSporeType(e.getType()) || bench) return false;
        var server = level.getServer();
        var planet = dev.rezus.vivacore.planets.Planets.of(level);
        if (planet != null) return dev.rezus.vivacore.planets.Planets.refuses(level, planet, e, saved);
        if (dev.rezus.vivacore.zones.Nexus.isOurs(e)) return dev.rezus.vivacore.structures.Structures.nexusDestroyed(server);
        if (dev.rezus.vivacore.orion.Early.isProto(e) && !finale(level)) return true;
        if (!saved && dev.rezus.vivacore.zones.Nexus.crowded(level, e)) return true;
        boolean grows = dev.rezus.vivacore.zones.Front.grows(e.getType());
        if (locked(server)) return grows || !dev.rezus.vivacore.zones.Front.covers(level, e.blockPosition());
        if (finale(level) || saved) return false;
        if (dev.rezus.vivacore.structures.Structures.nexusDestroyed(server)) return true;
        return grows && !dev.rezus.vivacore.zones.Front.infects(level, e.blockPosition());
    }

    /** Закрыто ли заражение стадией. */
    public static boolean locked(net.minecraft.server.MinecraftServer server) {
        return dev.rezus.vivacore.stage.ServerStage.get(server) < VivaConfig.sporeOpenStage();
    }

    /** Выполнить действие так, будто его делает тикающая сущность Spore. */
    public static void runAsSpore(Runnable action) {
        depth++;
        spore++;
        try {
            action.run();
        } finally {
            depth = Math.max(0, depth - 1);
            spore = Math.max(0, spore - 1);
        }
    }
}
