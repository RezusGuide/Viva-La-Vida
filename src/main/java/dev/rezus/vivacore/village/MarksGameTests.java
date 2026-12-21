package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaCore;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Тип здания и жильцы (Д1, часть 3.2). Всё за один тик, отметки мира возвращаются на место. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MarksGameTests {
    private MarksGameTests() {}

    /** Тип ставится, сохраняется и снимается; жильцы — только у жилого, каждый в одном доме; здание убрали — всё забыто. */
    @GameTest(template = "empty", batch = "residents")
    public static void buildingTypeIsKept(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var storage = server.overworld().getDataStorage();
        ReputationData was = ReputationData.get(server);
        try {
            storage.set(ReputationData.ID, new ReputationData());
            BlockPos a = h.absolutePos(BlockPos.ZERO), b = h.absolutePos(new BlockPos(3, 3, 3));
            String box = a.getX() + " " + a.getY() + " " + a.getZ() + " " + b.getX() + " " + b.getY() + " " + b.getZ();
            run(h, box + " one");
            run(h, box + " two");
            run(h, "type one tavern");
            run(h, "type two castle"); // такого типа нет
            run(h, "type three shop"); // такого здания нет
            ReputationData d = ReputationData.get(server);
            h.assertTrue(d.kinds.size() == 1 && Marks.buildings(server, Marks.Kind.TAVERN).size() == 1, "типы: " + d.kinds);
            run(h, "home one fisher"); // в таверне не живут
            h.assertTrue(d.homes.isEmpty(), "жильцы в таверне: " + d.homes);

            run(h, "type one house");
            run(h, "type two house");
            run(h, "home one fisher painter");
            run(h, "home two nobody"); // такого жителя нет
            run(h, "home two painter");
            h.assertTrue(List.of("fisher").equals(d.homes.get("one")) && List.of("painter").equals(d.homes.get("two")), "житель живёт в одном доме: " + d.homes);
            h.assertTrue(Marks.taken(server, a) && !Marks.home(server, "fisher").isEmpty() && Marks.home(server, "reader").isEmpty(), "дом занят жильцами");

            ReputationData copy = ReputationData.load(d.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(copy.kinds.equals(d.kinds) && copy.homes.equals(d.homes) && copy.buildings.keySet().equals(d.buildings.keySet()), "сохранилось не всё: " + copy.kinds + " " + copy.homes);

            run(h, "type one none");
            h.assertTrue(!d.kinds.containsKey("one") && !d.homes.containsKey("one") && d.buildings.containsKey("one"), "тип снят, здание осталось: " + d.kinds + " " + d.homes);
            run(h, "home two");
            h.assertTrue(d.homes.isEmpty() && d.kinds.get("two") == Marks.Kind.HOUSE, "выселили, тип остался");
            run(h, "remove two");
            h.assertTrue(d.kinds.isEmpty(), "здание убрали, а тип остался: " + d.kinds);

            run(h, "type one elder");
            h.assertTrue(!Marks.home(server, "elder").isEmpty() && Marks.home(server, "reader").isEmpty(), "в доме старосты живёт староста");
        } finally {
            storage.set(ReputationData.ID, was);
        }
        h.succeed();
    }

    private static void run(GameTestHelper h, String c) {
        var server = h.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "viva admin village building " + c);
    }
}
