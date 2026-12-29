package dev.rezus.vivacore.zones;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.Structures;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Обитатели построек Spore. Номеров в «09 Тесты» нет. В среде разработки Spore нет: её моба играет зомби. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DwellersGameTests {
    private DwellersGameTests() {}

    /** Комната 5×3×5 с полом и крышей; Нексус рядом, фронт дошёл. */
    private static void room(GameTestHelper h, int stage, boolean lab, Consumer<Dwellers.Site> body) {
        List<? extends String> names = VivaConfig.protectionSporeNamespaces();
        VivaConfig.PROTECTION_SPORE_NAMESPACES.set(List.of("minecraft"));
        ServerLevel level = h.getLevel();
        try {
            FrontGameTests.world(h, 500, stage, ignored -> {
                // середина чанка, который держит тест, и повыше соседей: в соседнем чанке существа не тикают
                BlockPos at = new net.minecraft.world.level.ChunkPos(h.absolutePos(BlockPos.ZERO)).getMiddleBlockPosition(h.absolutePos(BlockPos.ZERO).getY() + 30);
                Front.set(level.getServer(), 3000);
                Front.reset();
                BoundingBox box = new BoundingBox(at.getX() - 2, at.getY(), at.getZ() - 2, at.getX() + 2, at.getY() + 2, at.getZ() + 2);
                for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, -1, 2))) {
                    level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(p.above(4), Blocks.STONE.defaultBlockState());
                }
                Dwellers.Site site = new Dwellers.Site("test:room@" + at.toShortString(), lab, box, List.of(box), List.of("minecraft:zombie|1"));
                try {
                    body.accept(site);
                } finally {
                    clear(level, box);
                    for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 3, 2))) level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                    Dwellers.Data.get(level.getServer()).left.remove(site.key());
                    Front.reset();
                }
            });
        } finally {
            VivaConfig.PROTECTION_SPORE_NAMESPACES.set(names);
        }
    }

    private static List<Zombie> mobs(ServerLevel level, BoundingBox box) {
        return level.getEntitiesOfClass(Zombie.class, AABB.of(box).inflate(2));
    }

    /** Почему моб не встал: для разбора упавшего теста. */
    private static String why(ServerLevel level, Dwellers.Site s) {
        BlockPos at = s.box().getCenter().atY(s.box().minY());
        var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        z.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        boolean in = level.addFreshEntity(z);
        z.discard();
        return "место есть " + Front.room(level.getServer()) + ", тикает " + level.isPositionEntityTicking(at) + ", пускают " + in + ", блоки " + level.getBlockState(at) + " " + level.getBlockState(at.below())
                + ", игроков " + level.players().size() + ", тесно " + Nexus.crowded(level, z) + ", уже тут " + mobs(level, s.box()).size();
    }

    private static void clear(ServerLevel level, BoundingBox box) {
        mobs(level, box).forEach(Zombie::discard);
    }

    /** Места мало, и случай может не найти его с первого раза: в игре заход повторяется каждые две секунды. */
    private static int visits(ServerLevel level, Dwellers.Site s) {
        int n = 0;
        for (int i = 0; i < 20; i++) n += Dwellers.visit(level, s);
        return n;
    }

    /** Стадия 3 — пусто; стадия 4 — заселилась один раз; после сохранения и загрузки — не повторилась. */
    @GameTest(template = "empty", batch = "front")
    public static void dwellersMoveInOnce(GameTestHelper h) {
        room(h, 3, false, s -> {
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            Dwellers.Data d = Dwellers.Data.get(server);
            h.assertTrue(visits(level, s) == 0 && !d.left.containsKey(s.key()), "стадия 3 — пусто и не отмечено");
            ServerStage.set(server, 4);
            int due = Dwellers.due(s.box());
            h.assertTrue(due == VivaConfig.dwellersMin(), "маленькой комнате — наименьшее число: " + due);
            h.assertTrue(visits(level, s) == due && mobs(level, s.box()).size() == due, "стадия 4 — заселилась: " + mobs(level, s.box()).size());
            h.assertTrue(mobs(level, s.box()).stream().allMatch(z -> z.isPersistenceRequired() && !z.getTags().contains(Front.TAG)), "живут тут и без игроков");
            clear(level, s.box());
            h.assertTrue(visits(level, s) == 0, "убитые не возвращаются");
            Dwellers.Data again = Dwellers.Data.load(d.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(Integer.valueOf(0).equals(again.left.get(s.key())), "после перезапуска отметка на месте");
        });
    }

    /** Кто уже есть — засчитан; нет места под общим пределом — встанут позже. */
    @GameTest(template = "empty", batch = "front")
    public static void dwellersWaitForRoom(GameTestHelper h) {
        int limit = VivaConfig.frontMobsPerPlayer();
        try {
            room(h, 4, false, s -> {
                ServerLevel level = h.getLevel();
                int due = Dwellers.due(s.box());
                VivaConfig.FRONT_MOBS_PER_PLAYER.set(1);
                h.assertTrue(visits(level, s) == 1, "предел 1 — встал один");
                VivaConfig.FRONT_MOBS_PER_PLAYER.set(20);
                h.assertTrue(visits(level, s) == due - 1 && mobs(level, s.box()).size() == due, "место освободилось — встали остальные");
                Dwellers.Data.get(level.getServer()).left.remove(s.key());
                h.assertTrue(visits(level, s) == 0 && mobs(level, s.box()).size() == due, "обитатели есть — только отметка");
            });
        } finally {
            VivaConfig.FRONT_MOBS_PER_PLAYER.set(limit);
        }
    }

    /** Лаборатория понемногу пополняется, но не раньше срока и не больше положенного. */
    @GameTest(template = "empty", batch = "front")
    public static void labsRefill(GameTestHelper h) {
        room(h, 4, true, s -> {
            ServerLevel level = h.getLevel();
            int due = Dwellers.due(s.box());
            h.assertTrue(visits(level, s) == due, "заселилась и не растёт сверх положенного");
            clear(level, s.box());
            h.assertTrue(Dwellers.visit(level, s) == 0, "сразу после — рано");
            Dwellers.reset();
            Dwellers.visit(level, s); // отсчёт начался
            h.assertTrue(mobs(level, s.box()).isEmpty(), "срок не вышел");
            int seconds = VivaConfig.dwellersRefillSeconds();
            VivaConfig.DWELLERS_REFILL_SECONDS.set(2);
            try {
                h.assertTrue(Dwellers.refill(level, s, level.getGameTime() + 41) > 0, "срок вышел — появились: " + why(level, s));
            } finally {
                VivaConfig.DWELLERS_REFILL_SECONDS.set(seconds);
            }
            h.assertTrue(mobs(level, s.box()).stream().allMatch(z -> z.getTags().contains(Front.TAG)), "далеко от игроков их уберёт фронт");
        });
    }

    /** Где кровать игрока — не заселяем и не отмечаем; Нексуса нет — тоже. */
    @GameTest(template = "empty", batch = "front")
    public static void dwellersRespectHomes(GameTestHelper h) {
        room(h, 4, false, s -> {
            ServerLevel level = h.getLevel();
            Dwellers.Data d = Dwellers.Data.get(level.getServer());
            UUID owner = UUID.randomUUID();
            d.beds.put(owner, s.box().getCenter());
            try {
                h.assertTrue(visits(level, s) == 0 && !d.left.containsKey(s.key()), "тут спит игрок");
            } finally {
                d.beds.remove(owner);
            }
            Structures.setNexusDestroyed(level.getServer(), true);
            h.assertTrue(visits(level, s) == 0, "Нексуса нет — никого");
        });
    }

    @GameTest(template = "empty", batch = "front")
    public static void dwellersListsAreValid(GameTestHelper h) {
        h.assertTrue(Dwellers.ours("spore:lab") && Dwellers.ours("inqui:moss_lab") && !Dwellers.ours("inqui:arena") && !Dwellers.ours("minecraft:village_plains"), "какие постройки");
        h.assertTrue(Dwellers.pick(List.of(), RandomSource.create(1)) == null, "пустой список");
        Map<String, Integer> got = new java.util.HashMap<>();
        RandomSource r = RandomSource.create(1);
        for (int i = 0; i < 2000; i++) got.merge(Dwellers.pick(List.copyOf(VivaConfig.dwellersLabMobs()), r), 1, Integer::sum);
        h.assertTrue(got.size() == VivaConfig.dwellersLabMobs().size() && got.get("spore:inf_hazmat") > got.get("spore:biobloob") * 3, "по весам: " + got);
        h.succeed();
    }
}
