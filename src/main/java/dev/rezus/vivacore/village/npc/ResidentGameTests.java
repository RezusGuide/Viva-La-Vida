package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Жители деревни: кто есть, что от кота осталось и что выключено (Д1). Номера в «09 Тесты» нет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ResidentGameTests {
    private ResidentGameTests() {}

    private static final String BATCH = "residents";

    private static Resident spawn(GameTestHelper h, String id, int x, int z) {
        return Residents.spawn(h.getLevel(), id, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 1, z))), 0);
    }

    private static void floor(GameTestHelper h, int size) {
        for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) h.setBlock(x, 0, z, Blocks.STONE);
    }

    /** Файлы всех восьми прочитаны, облик у каждого свой. */
    @GameTest(template = "empty", batch = BATCH)
    public static void residentFilesLoad(GameTestHelper h) {
        Set<String> want = Set.of("elder", "fisher", "counter", "grumbler", "gardener", "painter", "reader", "trader");
        h.assertTrue(Residents.ids().containsAll(want), "прочитаны не все жители: " + Residents.ids());
        long coats = want.stream().map(i -> Residents.look(i).coat()).distinct().count();
        h.assertTrue(coats == want.size(), "у жителей повторяется шерсть: разных " + coats);
        h.succeed();
    }

    /** Свернул с пути «шаг в шаг» (Р7) к новому месту: у такого пути нет цели, и поиск нового ронял сервер (22.12, копия мира «сервера»). */
    @GameTest(template = "empty", batch = BATCH)
    public static void newPathAfterSteps(GameTestHelper h) {
        floor(h, 8);
        Resident r = spawn(h, "fisher", 1, 1);
        r.setOnGround(true);
        BlockPos from = h.absolutePos(new BlockPos(1, 1, 1));
        List<Node> nodes = new ArrayList<>();
        for (int i = 0; i < 5; i++) nodes.add(new Node(from.getX() + i, from.getY(), from.getZ()));
        r.walkSteps(new Path(nodes, from.offset(4, 0, 0), true), 1);
        h.assertTrue(!r.getNavigation().isDone(), "идёт шаг в шаг");
        r.getNavigation().createPath(from.offset(0, 0, 5), 0);
        h.succeed();
    }

    /** Сохранение и загрузка: тот же житель, облик и предмет — из файла. */
    @GameTest(template = "empty", batch = BATCH)
    public static void residentSurvivesReload(GameTestHelper h) {
        floor(h, 3);
        Resident a = spawn(h, "fisher", 1, 1);
        CompoundTag tag = new CompoundTag();
        h.assertTrue(a.save(tag), "житель не сохранился");
        a.discard();
        h.assertTrue(EntityType.loadEntityRecursive(tag, h.getLevel(), e -> e) instanceof Resident b && b.who().equals("fisher")
                && b.look().equals(Residents.look("fisher")) && b.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.FISHING_ROD)
                && b.isPersistenceRequired(), "после загрузки это уже не рыбак");
        h.succeed();
    }

    /** Кошачье выключено: не приручить рыбой, не увести на поводке, не усадить в лодку. */
    @GameTest(template = "empty", batch = BATCH)
    public static void residentIsNotAPet(GameTestHelper h) {
        floor(h, 3);
        Resident r = spawn(h, "reader", 1, 1);
        var p = TestPlayers.player(h, new BlockPos(1, 1, 2));
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.COD, 64));
        for (int i = 0; i < 20; i++) p.interactOn(r, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertFalse(r.isTame(), "жителя приручили рыбой");
        h.assertTrue(p.getMainHandItem().getCount() == 64, "житель съел рыбу игрока");
        h.assertFalse(r.canBeLeashed(), "жителя можно взять на поводок");
        var boat = EntityType.BOAT.create(h.getLevel());
        h.assertFalse(r.startRiding(boat, true), "жителя можно усадить в лодку");
        h.succeed();
    }

    /** Житель ростом почти в два блока: спрыгнув на грядку, не вытопчет её (у кошки на это мало веса, у жителя хватило бы). */
    @GameTest(template = "empty", batch = BATCH)
    public static void residentSparesFarmland(GameTestHelper h) {
        floor(h, 3);
        BlockPos at = new BlockPos(1, 0, 1);
        h.setBlock(at, Blocks.FARMLAND);
        Resident r = spawn(h, "gardener", 1, 1);
        var state = h.getBlockState(at);
        for (int i = 0; i < 5; i++) state.getBlock().fallOn(h.getLevel(), state, h.absolutePos(at), r, 3f);
        h.assertBlockPresent(Blocks.FARMLAND, at);
        h.succeed();
    }

    /** Соседние чанки держим активными: тест включает только свой, а за его краем мобы стоят. */
    private static void chunks(GameTestHelper h, boolean on) {
        ChunkPos c = new ChunkPos(h.absolutePos(BlockPos.ZERO));
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) h.getLevel().setChunkForced(c.x + x, c.z + z, on);
    }

    /** Крипер убегает от жителя сам: житель — наследник ванильного кота. Далеко ли он уйдёт, решает случай, поэтому смотрим на саму цель бегства. */
    @GameTest(template = "empty", batch = "residents_creeper", timeoutTicks = 200)
    public static void creeperFleesResident(GameTestHelper h) {
        chunks(h, true);
        floor(h, 16);
        Resident r = spawn(h, "grumbler", 2, 2);
        r.setNoAi(true);
        var creeper = h.spawn(EntityType.CREEPER, new BlockPos(4, 1, 4));
        creeper.setPersistenceRequired();
        double start = creeper.distanceTo(r);
        boolean[] fled = {false};
        h.onEachTick(() -> {
            fled[0] |= creeper.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.isRunning() && g.getGoal() instanceof AvoidEntityGoal<?>);
            if (h.getTick() == 190) chunks(h, false); // не успел — чанки всё равно отпускаем
        });
        h.succeedWhen(() -> {
            h.assertTrue(creeper.isAlive() && fled[0] && creeper.distanceTo(r) > start + 1,
                    "крипер не убегает: жив " + creeper.isAlive() + " (" + creeper.getRemovalReason() + ", урон " + creeper.getLastDamageSource() + ")" + ", бежал " + fled[0] + ", " + creeper.distanceTo(r));
            chunks(h, false);
        });
    }
}
