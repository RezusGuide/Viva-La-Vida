package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.builder.MoveIn;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.village.Reputation;
import dev.rezus.vivacore.village.ReputationData;
import dev.rezus.vivacore.village.VillageData;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Один дом вместо двух и бумага для соседа (Р2, шаг 5). Номеров в «09 Тесты» нет. Всё за один тик, на площадке в воздухе. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HomeLinkGameTests {
    private HomeLinkGameTests() {}

    private static final String BATCH = "design_migration";
    private static final UUID A = new UUID(0, 0xa1), B = new UUID(0, 0xb1), C = new UUID(0, 0xc1);

    /** Площадка 24×12, точка деревни на ней, дом 6×6 с дверью на запад (к деревне), двумя кроватями. Записи мира после теста — прежние. */
    private static final class Yard {
        final GameTestHelper h;
        final ServerLevel level;
        final MinecraftServer server;
        final BlockPos o, door, bed, spare;

        Yard(GameTestHelper h) {
            this.h = h;
            level = h.getLevel();
            server = level.getServer();
            o = h.absolutePos(new BlockPos(0, 90, 0));
            door = o.offset(12, 1, 5);
            bed = o.offset(16, 1, 3);
            spare = o.offset(16, 1, 6);
        }

        void set(int x, int y, int z, BlockState s) {
            level.setBlock(o.offset(x, y, z), s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }

        void build() {
            for (int x = 0; x < 20; x++) for (int z = 0; z < 12; z++) for (int y = 0; y <= 4; y++) {
                boolean house = x >= 12 && x <= 17 && z >= 2 && z <= 7, wall = x == 12 || x == 17 || z == 2 || z == 7;
                set(x, y, z, (y == 0 ? Blocks.STONE : house && (y == 4 || wall) ? Blocks.OAK_PLANKS : Blocks.AIR).defaultBlockState());
            }
            BlockState d = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
            set(12, 1, 5, d);
            set(12, 2, 5, d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            for (int z : new int[]{3, 6}) {
                BlockState b = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST);
                set(15, 1, z, b.setValue(BedBlock.PART, BedPart.FOOT));
                set(16, 1, z, b.setValue(BedBlock.PART, BedPart.HEAD));
            }
        }

        void run(Runnable body) {
            var store = level.getDataStorage();
            VillageData village = VillageData.get(server);
            ResidentData residents = ResidentData.get(server);
            ReputationData marks = ReputationData.get(server);
            HomeData homes = HomeData.get(server);
            var players = List.copyOf(level.players());
            build();
            set(store, VillageData.ID, new VillageData());
            set(store, ResidentData.ID, new ResidentData());
            set(store, ReputationData.ID, new ReputationData());
            set(store, HomeData.ID, new HomeData());
            Population.reset();
            try {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                        "viva admin village set " + o.offset(4, 1, 5).getX() + " " + (o.getY() + 1) + " " + o.offset(4, 1, 5).getZ());
                body.run();
            } finally {
                set(store, VillageData.ID, village);
                set(store, ResidentData.ID, residents);
                set(store, ReputationData.ID, marks);
                set(store, HomeData.ID, homes);
                Population.reset();
                level.players().removeIf(p -> !players.contains(p));
                for (int x = 0; x < 20; x++) for (int z = 0; z < 12; z++) for (int y = 4; y >= 0; y--) set(x, y, z, Blocks.AIR.defaultBlockState());
            }
            h.succeed();
        }

        private static void set(net.minecraft.world.level.storage.DimensionDataStorage store, String id, SavedData d) {
            store.set(id, d);
        }

        GlobalPos at(BlockPos p) {
            return GlobalPos.of(Level.OVERWORLD, p);
        }
    }

    private static PlayerHomes.Home box(int x) {
        LongOpenHashSet cells = new LongOpenHashSet();
        for (BlockPos p : BlockPos.betweenClosed(x, 70, 0, x + 3, 72, 3)) cells.add(p.asLong());
        return new PlayerHomes.Home(new BlockPos(x - 1, 70, 1), new BlockPos(x - 2, 70, 1), cells);
    }

    /** Старые записи обоих домов: ничего не потеряно, дом с печатью и отметка на нём — одно, подселённые остались где были. */
    @GameTest(template = "empty", batch = BATCH)
    public static void oldHomeRecordsJoin(GameTestHelper h) {
        var reg = h.getLevel().registryAccess();
        HomeData homes = new HomeData();
        homes.approve(List.of(A, B), 2, GlobalPos.of(Level.OVERWORLD, new BlockPos(101, 70, 1)));
        CompoundTag before = homes.save(new CompoundTag(), reg), old = new CompoundTag(), marks = new CompoundTag(), fisher = new CompoundTag(), painter = new CompoundTag();
        h.assertTrue(!before.toString().contains("marked"), "запись одобренного дома — как раньше");
        homes = HomeData.load(before, reg);
        marks.put(A.toString(), box(100).save());
        marks.put(C.toString(), box(300).save());
        old.put("@homes", marks);
        fisher.putUUID("lodge", A);
        fisher.putLong("bed", new BlockPos(102, 70, 2).asLong());
        painter.putUUID("lodge", C);
        old.put("fisher", fisher);
        old.put("painter", painter);

        ResidentData residents = ResidentData.load(old, reg);
        h.assertTrue(residents.save(new CompoundTag(), reg).getCompound("@homes").getAllKeys().equals(marks.getAllKeys()) && residents.save(new CompoundTag(), reg).getCompound("fisher").hasUUID("lodge"), "до переноса записи целы");
        residents.move(homes);
        HomeData.Home ab = homes.homeOf(A).orElseThrow(), c = homes.marked(C);
        h.assertTrue(ab.walls() != null && ab.members().equals(List.of(A, B)) && homes.marked(A) == null, "отметка A стала стенами дома с печатью, хозяева — оба");
        h.assertTrue(c != null && c.walls().equals(box(300)) && homes.homeOf(C).isEmpty() && homes.homes().size() == 1, "отметка без печати осталась и печатью не стала");
        h.assertTrue(residents.entry("fisher").lodge == ab.id() && residents.entry("painter").lodge == c.id() && residents.entry("fisher").bed != null, "жильцы в своих домах");

        ResidentData again = ResidentData.load(residents.save(new CompoundTag(), reg), reg);
        HomeData copy = HomeData.load(homes.save(new CompoundTag(), reg), reg);
        h.assertTrue(copy.sameContent(homes) && again.entry("fisher").lodge == ab.id() && !again.save(new CompoundTag(), reg).contains("@homes"), "сохранилось");
        ResidentData.load(old, reg).move(copy); // сервер упал между записью двух файлов
        h.assertTrue(copy.sameContent(homes), "второй перенос ничего не двоит");
        h.succeed();
    }

    /** Печать сама находит дверь и стены; хозяева — все из бумаги; отметка остаётся той же записью; переезд; гостей можно не звать. */
    @GameTest(template = "empty", batch = BATCH)
    public static void stampedHomeWelcomesGuests(GameTestHelper h) {
        Yard y = new Yard(h);
        y.run(() -> {
            HomeData homes = HomeData.get(y.server);
            PlayerHomes.Home walls = PlayerHomes.find(y.level, y.bed), outside = PlayerHomes.find(y.level, y.door.west(2));
            h.assertTrue(walls != null && walls.door.equals(y.door) && walls.outside.equals(y.door.west()) && walls.inside(y.o.offset(14, 1, 5)), "дом по кровати: " + (walls == null ? null : walls.door));
            h.assertTrue(walls.equals(outside), "дом по месту у двери");
            ServerPlayer a = dev.rezus.vivacore.gametest.TestPlayers.player(h, BlockPos.ZERO), b = dev.rezus.vivacore.gametest.TestPlayers.player(h, BlockPos.ZERO);
            HomeData.Home marked = homes.mark(a.getUUID(), walls);
            HomeData.Home home = homes.stamp(List.of(a.getUUID(), b.getUUID()), y.at(y.bed), PlayerHomes.find(y.level, y.bed));
            h.assertTrue(home == marked && home.approved() && home.members().size() == 2 && homes.all().size() == 1, "отметка и печать — одна запись: " + homes.all().size());
            h.assertTrue(PlayerHomes.inside(y.level, y.o.offset(14, 1, 5)), "жители сами в дом не ходят");

            // дома второй жилец, первого в сети нет — гость идёт к нему
            b.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            b.setPos(Vec3.atBottomCenterOf(y.o.offset(14, 1, 5)));
            y.level.players().add(b);
            Reputation.add(b, 70 - Reputation.get(b), "тест");
            Population.alwaysVisit = Population.quiet = true;
            Resident fisher = Residents.create(y.level, "fisher", Vec3.atBottomCenterOf(y.o.offset(4, 1, 5)), 0);
            PlayerHomes.Home visit = Population.visitFor(y.level, fisher, Schedule.now(24000 + 9170, 0, ResidentConfig.DAY, 90));
            h.assertTrue(visit != null && b.getUUID().equals(visit.host), "гость — к любому из хозяев: " + visit);

            h.assertTrue(Population.unmark(y.server, a.getUUID()) && home.walls() == null && home.approved() && homes.homeOf(b.getUUID()).isPresent(), "гостей не звать — печать остаётся");
            PlayerHomes.LOOKED.clear();
            PlayerHomes.refresh(y.level);
            h.assertTrue(home.walls() == null, "и сами стены не возвращаются");
            homes.mark(a.getUUID(), PlayerHomes.find(y.level, y.bed));
            h.assertTrue(home.walls() != null && homes.all().size() == 1, "отметил снова — тот же дом");

            HomeData.Home next = homes.stamp(List.of(a.getUUID()), y.at(y.o.offset(200, 0, 0)), null); // переехал один
            h.assertTrue(home.members().equals(List.of(b.getUUID())) && next.members().equals(List.of(a.getUUID())), "сосед остался при своём доме");
        });
    }

    /** Дом одобрили, пока он не закрыт: закрыли — стены нашлись сами. Чужой дом так не забрать. */
    @GameTest(template = "empty", batch = BATCH)
    public static void unfinishedHomeFindsWalls(GameTestHelper h) {
        Yard y = new Yard(h);
        y.run(() -> {
            HomeData homes = HomeData.get(y.server);
            y.set(14, 4, 5, Blocks.AIR.defaultBlockState());
            HomeData.Home home = homes.stamp(List.of(A), y.at(y.bed), PlayerHomes.find(y.level, y.bed));
            PlayerHomes.refresh(y.level);
            h.assertTrue(home.walls() == null, "дыра в крыше — стен нет");
            y.set(14, 4, 5, Blocks.OAK_PLANKS.defaultBlockState());
            PlayerHomes.refresh(y.level);
            h.assertTrue(home.walls() == null, "без перемен второй раз не ищем");
            PlayerHomes.changed(y.level, y.o.offset(14, 4, 5));
            PlayerHomes.refresh(y.level);
            h.assertTrue(home.walls() != null && homes.homeOf(A).orElseThrow() == home, "крышу закрыли — дом нашёлся");

            homes.remove(A);
            homes.mark(C, PlayerHomes.find(y.level, y.bed));
            HomeData.Home other = homes.approve(List.of(B), 2, y.at(y.bed)).home();
            h.assertTrue(other.members().contains(B), "строитель решает, чей дом");
        });
    }

    /** Бумага для соседа: кровать хозяина не предлагаем, преграду видно, житель без кровати въезжает, иначе место ждёт. */
    @GameTest(template = "empty", batch = BATCH)
    public static void neighbourPaperChecksWay(GameTestHelper h) {
        Yard y = new Yard(h);
        y.run(() -> {
            HomeData homes = HomeData.get(y.server);
            HomeData.Home home = homes.stamp(List.of(A), y.at(y.bed), PlayerHomes.find(y.level, y.bed));
            MoveIn.Walk walk = MoveIn.handler.walk(y.level, y.bed);
            h.assertTrue(walk.ok() && y.spare.equals(walk.at()), "дорога к свободной кровати: " + walk);
            for (int z = 0; z < 12; z++) for (int up = 1; up <= 3; up++) y.set(9, up, z, Blocks.STONE.defaultBlockState());
            MoveIn.Walk shut = MoveIn.handler.walk(y.level, y.bed);
            h.assertTrue(!shut.ok() && shut.at() != null, "стена поперёк дороги: " + shut);
            for (int z = 0; z < 12; z++) for (int up = 1; up <= 3; up++) y.set(9, up, z, Blocks.AIR.defaultBlockState());
            Population.routes.forget();

            ResidentData data = ResidentData.get(y.server);
            for (String who : Residents.ids()) data.entry(who).bed = y.o.offset(0, 200, 0); // всем есть где жить
            MoveIn.handler.accepted(y.level, y.bed, null);
            h.assertTrue(home.rooms().equals(List.of(y.spare)) && Lodging.rooms(y.level).size() == 1, "место ждёт: " + home.rooms());
            data.entry("fisher").bed = null;
            MoveIn.handler.accepted(y.level, y.bed, null);
            h.assertTrue(data.entry("fisher").lodge == home.id() && y.spare.equals(data.entry("fisher").bed) && home.rooms().isEmpty(), "въехал тот, кому негде жить");
            h.assertTrue(!MoveIn.handler.walk(y.level, y.bed).ok(), "свободных кроватей больше нет");
            h.assertTrue(Population.trial(y.level, "fisher").ok(), "и дорога домой есть");

            homes.remove(A); // дом без игроков, построенный для соседа
            data.entry("fisher").lodge = 0;
            data.entry("fisher").bed = null;
            MoveIn.handler.accepted(y.level, y.spare, null);
            HomeData.Home cottage = homes.byId(data.entry("fisher").lodge);
            h.assertTrue(cottage != null && cottage.members().isEmpty() && homes.homes().isEmpty(), "домик соседа — ничей и не в счёт стадии 3");
        });
    }
}
