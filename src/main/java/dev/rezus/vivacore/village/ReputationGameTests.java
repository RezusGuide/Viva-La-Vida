package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Репутация в деревне и бессмертные коты деревни (проверка Батыра 21.12, пп. 7–8). Номера в «09 Тесты» нет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ReputationGameTests {
    private ReputationGameTests() {}

    private static final String BATCH = "reputation";

    /** Деревня-коробка вокруг теста и чистая разметка; потом всё как было. */
    private static void with(GameTestHelper h, Runnable body) {
        var server = h.getLevel().getServer();
        HolderLookup.Provider reg = server.registryAccess();
        VillageData v = VillageData.get(server);
        CompoundTag village = v.save(new CompoundTag(), reg);
        ReputationData d = ReputationData.get(server);
        CompoundTag rep = d.save(new CompoundTag(), reg);
        v.box = BoundingBox.fromCorners(h.absolutePos(new BlockPos(-2, 0, -2)), h.absolutePos(new BlockPos(12, 8, 12)));
        v.point = h.absolutePos(new BlockPos(5, 1, 5));
        d.buildings.clear();
        d.paths.clear();
        d.placed.clear();
        d.gifts.clear();
        d.moving.clear();
        try {
            body.run();
        } finally {
            VillageData ov = VillageData.load(village, reg);
            v.box = ov.box;
            v.point = ov.point;
            v.elder = ov.elder;
            v.elderHome = ov.elderHome;
            ReputationData od = ReputationData.load(rep, reg);
            d.buildings.clear();
            d.buildings.putAll(od.buildings);
            d.paths.clear();
            d.paths.addAll(od.paths);
            d.placed.clear();
            d.placed.putAll(od.placed);
            d.gifts.clear();
            d.gifts.putAll(od.gifts);
            d.moving.clear();
            d.moving.addAll(od.moving);
            d.setDirty();
        }
        h.succeed();
    }

    /**
     * Дорожка (21.12, Батыр размечал её кусками по 4 блока): диагональ, ступени вверх и вниз, гравий вперемешку с гравийным
     * кирпичом и тропинкой отмечаются целиком; камень, отдельный гравий и гравий вне деревни — нет. Предел, повтор и remove.
     */
    @GameTest(template = "empty", batch = "reputation")
    public static void pathIsMarkedWhole(GameTestHelper h) {
        with(h, () -> {
            var level = h.getLevel();
            ReputationData d = ReputationData.get(level.getServer());
            // без Supplementaries (дев) вместо кирпича — тропинка: важно, что вид блока другой
            var brick = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(
                    net.minecraft.resources.ResourceLocation.parse("supplementaries:gravel_bricks")).orElse(Blocks.DIRT_PATH);
            int[][] at = {{0, 1, 0}, {1, 1, 0}, {2, 1, 1}, {3, 1, 2}, {4, 2, 2}, {5, 3, 3}, {5, 3, 4}, {6, 2, 5}, {7, 1, 6}, {7, 1, 7}, {8, 1, 8}, {9, 1, 9}};
            var kinds = List.of(Blocks.GRAVEL, brick, Blocks.DIRT_PATH);
            for (int i = 0; i < at.length; i++) put(h, h.absolutePos(new BlockPos(at[i][0], at[i][1], at[i][2])), kinds.get(i % 3).defaultBlockState());
            BlockPos start = h.absolutePos(new BlockPos(0, 1, 0)), end = h.absolutePos(new BlockPos(9, 1, 9));
            BlockPos stone = h.absolutePos(new BlockPos(1, 1, 1)), alone = h.absolutePos(new BlockPos(9, 1, 2)), outside = h.absolutePos(new BlockPos(60, 1, 60));
            put(h, stone, Blocks.STONE.defaultBlockState());
            put(h, alone, Blocks.GRAVEL.defaultBlockState());
            Reputation.Path path = Reputation.path(level, start);
            h.assertTrue(path != null && path.total() == at.length && path.added() == at.length && !path.full(), "дорожка целиком, а не " + (path == null ? "ничего" : path.total()));
            h.assertTrue(d.paths.contains(end.asLong()) && !d.paths.contains(stone.asLong()) && !d.paths.contains(alone.asLong()), "конец — да, камень и отдельный гравий — нет");
            h.assertTrue(Reputation.path(level, end).added() == 0, "с другого конца — та же дорожка");
            h.assertTrue(Reputation.path(level, stone) == null && Reputation.path(level, outside) == null, "камень и место вне деревни — отказ");
            Reputation.path(level, alone);
            h.assertTrue(Reputation.unpath(level.getServer(), stone) == 0 && Reputation.unpath(level.getServer(), end) == at.length, "снята вся дорожка");
            h.assertTrue(d.paths.size() == 1 && d.paths.contains(alone.asLong()), "соседняя дорожка осталась");
            int max = VivaConfig.REPUTATION_PATH_MAX.get();
            VivaConfig.REPUTATION_PATH_MAX.set(5);
            try {
                Reputation.Path cut = Reputation.path(level, start);
                h.assertTrue(cut.total() == 5 && cut.full(), "предел из конфига");
            } finally {
                VivaConfig.REPUTATION_PATH_MAX.set(max);
            }
        });
    }

    private static ServerPlayer survivor(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    private static BlockState put(GameTestHelper h, BlockPos pos, BlockState s) {
        h.getLevel().setBlockAndUpdate(pos, s);
        return s;
    }

    /** Камень в размеченном доме — минус; камень вне зданий и трава в доме — ничего; дорожка — минус. */
    @GameTest(template = "empty", batch = BATCH)
    public static void villageBlocks(GameTestHelper h) {
        with(h, () -> {
            ServerPlayer p = survivor(h);
            BlockPos house = h.absolutePos(new BlockPos(2, 1, 2)), grass = house.east(), field = h.absolutePos(new BlockPos(9, 1, 9)), path = h.absolutePos(new BlockPos(6, 1, 2));
            Reputation.building(p.server, "house", BoundingBox.fromCorners(house, house.east().above()));
            int start = Reputation.get(p);
            Reputation.broken(p, house, put(h, house, Blocks.STONE.defaultBlockState()));
            h.assertTrue(Reputation.get(p) == start - VivaConfig.REPUTATION_BREAK_VILLAGE.get(), "камень в доме — минус");
            Reputation.broken(p, grass, put(h, grass, Blocks.GRASS_BLOCK.defaultBlockState()));
            Reputation.broken(p, field, put(h, field, Blocks.STONE.defaultBlockState()));
            h.assertTrue(Reputation.get(p) == start - VivaConfig.REPUTATION_BREAK_VILLAGE.get(), "трава в доме и камень в поле — природа");
            put(h, path, Blocks.GRAVEL.defaultBlockState());
            put(h, path.east(), Blocks.GRAVEL.defaultBlockState());
            h.assertTrue(Reputation.path(h.getLevel(), path).total() == 2, "дорожка из двух блоков");
            Reputation.broken(p, path.east(), h.getLevel().getBlockState(path.east()));
            h.assertTrue(Reputation.get(p) == start - 2 * VivaConfig.REPUTATION_BREAK_VILLAGE.get(), "гравий дорожки — минус");
            ServerPlayer builder = TestPlayers.player(h, new BlockPos(1, 2, 1));
            builder.setGameMode(GameType.CREATIVE);
            int b = Reputation.get(builder);
            Reputation.broken(builder, path, h.getLevel().getBlockState(path));
            h.assertTrue(Reputation.get(builder) == b, "строитель в творческом — без штрафа");
        });
    }

    /** Свой поставленный блок — ничего; чужой — минус, даже в доме. */
    @GameTest(template = "empty", batch = BATCH)
    public static void placedBlocks(GameTestHelper h) {
        with(h, () -> {
            ServerPlayer me = survivor(h), other = survivor(h);
            BlockPos a = h.absolutePos(new BlockPos(3, 1, 3)), b = a.east();
            Reputation.building(me.server, "house", BoundingBox.fromCorners(a, b));
            Reputation.placed(me, a, put(h, a, Blocks.STONE.defaultBlockState()), List.of(a));
            Reputation.placed(me, b, put(h, b, Blocks.STONE.defaultBlockState()), List.of(b));
            int mine = Reputation.get(me), his = Reputation.get(other);
            Reputation.broken(me, a, h.getLevel().getBlockState(a));
            h.assertTrue(Reputation.get(me) == mine, "свой блок — без штрафа, хоть и в доме");
            Reputation.broken(other, b, h.getLevel().getBlockState(b));
            h.assertTrue(Reputation.get(other) == his - VivaConfig.REPUTATION_BREAK_OTHERS.get(), "чужой блок — минус");
            HolderLookup.Provider reg = me.server.registryAccess();
            ReputationData d = ReputationData.get(me.server);
            Reputation.placed(me, a, put(h, a, Blocks.STONE.defaultBlockState()), List.of(a));
            ReputationData copy = ReputationData.load(d.save(new CompoundTag(), reg), reg);
            h.assertTrue(me.getUUID().equals(copy.placed.get(a.asLong())) && copy.buildings.containsKey("house"), "запись и чтение");
        });
    }

    /** Подарок: перенёс за 10 минут — ничего; не поставил — минус; чужой подарок сломал — минус. */
    @GameTest(template = "empty", batch = BATCH)
    public static void giftMoves(GameTestHelper h) {
        with(h, () -> {
            ServerPlayer me = survivor(h), other = survivor(h);
            ReputationData d = ReputationData.get(me.server);
            BlockPos a = h.absolutePos(new BlockPos(2, 1, 6)), b = h.absolutePos(new BlockPos(8, 1, 6)), c = h.absolutePos(new BlockPos(4, 1, 9));
            for (BlockPos x : List.of(a, c)) {
                put(h, x, Blocks.HAY_BLOCK.defaultBlockState());
                d.gifts.put(x.asLong(), new ReputationData.Gift(me.getUUID(), "minecraft:hay_block"));
            }
            int start = Reputation.get(me);
            long now = h.getLevel().getGameTime();
            Reputation.broken(me, a, h.getLevel().getBlockState(a));
            h.assertTrue(d.moving.size() == 1 && Reputation.get(me) == start, "свой подарок убран — ждём");
            Reputation.placed(me, b, put(h, b, Blocks.HAY_BLOCK.defaultBlockState()), List.of(b));
            Reputation.checkGifts(me.server, now + 20 * 60 * 11);
            h.assertTrue(d.moving.isEmpty() && d.gifts.containsKey(b.asLong()) && Reputation.get(me) == start, "перенёс — без штрафа, подарок на новом месте");
            Reputation.broken(me, b, h.getLevel().getBlockState(b));
            Reputation.checkGifts(me.server, now + 20 * 60 * 5);
            h.assertTrue(Reputation.get(me) == start, "пять минут — ещё можно");
            Reputation.checkGifts(me.server, now + 20 * 60 * 11);
            h.assertTrue(Reputation.get(me) == start - VivaConfig.REPUTATION_GIFT_LOST.get(), "не поставил — минус");
            int his = Reputation.get(other);
            Reputation.broken(other, c, h.getLevel().getBlockState(c));
            h.assertTrue(Reputation.get(other) == his - VivaConfig.REPUTATION_BREAK_GIFT.get(), "чужой подарок — минус");
        });
    }

    /** Кот деревни: 30 урона от игрока — дома, целый; репутация ниже. Урон от огня — без штрафа. Рыба старосте — плюс раз в день. */
    @GameTest(template = "empty", batch = BATCH)
    public static void villageCatGoesHome(GameTestHelper h) {
        with(h, () -> {
            ServerPlayer p = survivor(h);
            Cat cat = EntityType.CAT.create(h.getLevel());
            BlockPos home = h.absolutePos(new BlockPos(5, 1, 5));
            cat.moveTo(Vec3.atBottomCenterOf(home));
            h.getLevel().addFreshEntity(cat);
            VillageCats.resident(cat);
            cat.teleportTo(home.getX() + 4.5, home.getY(), home.getZ() + 0.5);
            int start = Reputation.get(p);
            h.assertFalse(cat.hurt(h.getLevel().damageSources().inFire(), 4), "огонь не ранит");
            h.assertTrue(Reputation.get(p) == start && VillageCats.hurtSoFar(cat) == 4, "огонь — без штрафа, но в счёт");
            for (int i = 0; i < 4; i++) cat.hurt(h.getLevel().damageSources().playerAttack(p), 7);
            h.assertTrue(cat.isAlive() && cat.getHealth() == cat.getMaxHealth(), "жив и цел");
            h.assertTrue(cat.blockPosition().equals(home) && VillageCats.hurtSoFar(cat) == 0, "дома: " + cat.blockPosition());
            h.assertTrue(Reputation.get(p) == start - 4 * VivaConfig.REPUTATION_HIT_VILLAGE_CAT.get(), "репутация ниже: " + Reputation.get(p));
            // на его месте поставили блок: не внутрь, а рядом
            for (int y = 0; y < 2; y++) h.getLevel().setBlockAndUpdate(home.above(y), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            VillageCats.goHome(cat);
            h.assertTrue(!h.getLevel().getBlockState(cat.blockPosition()).isSuffocating(h.getLevel(), cat.blockPosition()) && cat.blockPosition().distManhattan(home) <= 4, "место занято — рядом: " + cat.blockPosition() + " от " + home);
            for (int y = 0; y < 2; y++) h.getLevel().setBlockAndUpdate(home.above(y), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            cat.discard();
            int before = Reputation.get(p);
            var fish = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COD, 2);
            h.assertTrue(Reputation.elderGift(p, fish) && fish.getCount() == 1, "рыбу староста взял");
            h.assertTrue(Reputation.elderGift(p, fish) && fish.getCount() == 1, "вторая за день — не берёт");
            h.assertTrue(Reputation.get(p) == before + VivaConfig.REPUTATION_ELDER_GIFT.get(), "плюс за угощение");
            h.assertFalse(Reputation.elderGift(p, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK)), "палка — не угощение");
        });
    }

    /** Уровни: «Холодно» — заказом меньше и дороже; «Чужак» — ни заказов, ни деревни при возрождении; «Изгой» — магия до 15. */
    @GameTest(template = "empty", batch = BATCH)
    public static void levelsMatter(GameTestHelper h) {
        with(h, () -> {
            ServerPlayer p = survivor(h);
            Reputation.set(p.server, p.getUUID(), VivaConfig.REPUTATION_LEVELS.get().get(0));
            h.assertTrue(Reputation.level(p) == Reputation.Level.FRIEND && Reputation.price(p) < 1 && Reputation.orders(p, 5) == 5, "друг");
            Reputation.set(p.server, p.getUUID(), 20);
            h.assertTrue(Reputation.level(p) == Reputation.Level.COLD && Reputation.price(p) > 1 && Reputation.orders(p, 5) == 4, "холодно");
            Reputation.set(p.server, p.getUUID(), 10);
            h.assertTrue(Reputation.orders(p, 5) == 0 && !Reputation.respawnsInVillage(p), "чужак");
            h.assertTrue(Reputation.shopAllows(p, net.minecraft.resources.ResourceLocation.parse("minecraft:cobblestone"), true)
                    && !Reputation.shopAllows(p, net.minecraft.resources.ResourceLocation.parse("minecraft:iron_ingot"), true), "чужаку — только сырьё");
            Reputation.set(p.server, p.getUUID(), 2);
            h.assertTrue(Reputation.shopClosed(p) && Reputation.elderSilent(p) && !Reputation.magicAllowed(p), "изгой");
            Reputation.set(p.server, p.getUUID(), 10);
            h.assertFalse(Reputation.magicAllowed(p), "магия молчит до 15");
            Reputation.set(p.server, p.getUUID(), 15);
            h.assertTrue(Reputation.magicAllowed(p), "15 — снова можно");
            Reputation.set(p.server, p.getUUID(), 150);
            h.assertTrue(Reputation.get(p) == VivaConfig.REPUTATION_MAX.get(), "потолок");
        });
    }

    /** Для тестов других частей: блок в деревне поставил этот игрок; null — забыть. */
    public static void placedBy(net.minecraft.server.level.ServerLevel level, BlockPos pos, @javax.annotation.Nullable java.util.UUID who) {
        var placed = ReputationData.get(level.getServer()).placed;
        if (who == null) placed.remove(pos.asLong());
        else placed.put(pos.asLong(), who);
    }
}
