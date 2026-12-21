package dev.rezus.vivacore.village.npc.client;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.npc.PopulationReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Только для разработки: деревня из четырёх домов на площадке в небе, восемь жителей живут по распорядку.
 * {@code runClient -PvivaQuickPlay=<мир> -PvivaDevAction=village -PvivaDevShots=300,480,660,840,1020}: зарядка, завтрак, личные дела,
 * ночь в доме, утро. В журнал — кто что делает и нагрузка.
 */
@EventBusSubscriber(modid = VivaCore.MOD_ID, value = Dist.CLIENT)
final class VillageDevScene {
    private VillageDevScene() {}

    private static final boolean ON = Boolean.getBoolean("vivacore.devScreenshots") && "village".equals(System.getProperty("vivacore.devAction"));
    private static final int Y = 150;
    private static int t;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON || mc.level == null || mc.player == null || mc.getSingleplayerServer() == null) return;
        if (mc.screen != null && !(mc.screen instanceof ReceivingLevelScreen)) mc.setScreen(null); // мод кота при входе спрашивает имя
        if (t == 0 && mc.screen != null) return;
        mc.options.hideGui = true;
        t++;
        if (t == 30) {
            mc.getWindow().setWindowed(1280, 720);
            mc.options.fov().set(60);
            server(mc, VillageDevScene::build);
        }
        if (t == 60) command(mc, "viva admin village set 0 " + Y + " 0");
        if (t == 62) command(mc, "execute positioned 0 " + Y + " 0 rotated 180 0 as @s run viva admin elder place");
        if (t == 64) marks(mc);
        if (t == 200) time(mc, 24000 + 300, -3, 4, -13, 0, 22); // зарядка
        if (t == 320) time(mc, 24000 + 1300, 4.5, 1.6, 0, 0, 22); // завтрак
        if (t == 500) time(mc, 24000 + 2300, 0, 9, -20, 0, 28); // личные дела
        if (t == 680) time(mc, 24000 + 17000, -13.5, 2.2, 8.5, -45, 25); // сон
        if (t == 860) time(mc, 48000 + 7300, 0, 9, -20, 0, 28); // прогулка
        if (t > 200 && t % 60 == 0) server(mc, (level, p) -> VivaCore.LOGGER.info("Viva Core: [{}] {}", t, PopulationReport.line(level)));
    }

    /** Дорожки крестом, юго-восточный дом — таверна, цветы — красивое место. */
    private static void marks(Minecraft mc) {
        command(mc, "execute positioned 0 " + Y + " 3 rotated 0 90 as @s run tp @s ~ ~ ~ ~ ~");
        command(mc, "viva admin village path");
        String b = "viva admin village building ";
        command(mc, b + "9 " + (Y - 1) + " -13 15 " + (Y + 3) + " -7 tavern");
        command(mc, b + "type tavern tavern");
        command(mc, b + "-8 " + (Y - 1) + " -5 -4 " + (Y + 1) + " -5 flowers");
        command(mc, b + "type flowers sight");
        command(mc, b + "-15 " + (Y - 1) + " 7 -9 " + (Y + 3) + " 13 readers");
        command(mc, b + "type readers house");
        command(mc, b + "home readers reader painter");
        command(mc, b + "list");
    }

    private interface Act {
        void run(ServerLevel level, ServerPlayer p);
    }

    private static void server(Minecraft mc, Act act) {
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) act.run(server.overworld(), p);
        });
    }

    private static void command(Minecraft mc, String c) {
        server(mc, (level, p) -> level.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c));
    }

    private static void time(Minecraft mc, long day, double x, double up, double z, float yaw, float pitch) {
        server(mc, (level, p) -> {
            level.setDayTime(day);
            p.teleportTo(level, x, Y + up, z, yaw, pitch);
        });
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState s) {
        level.setBlock(new BlockPos(x, Y + y, z), s, Block.UPDATE_CLIENTS);
    }

    private static void build(ServerLevel level, ServerPlayer p) {
        p.setGameMode(GameType.SPECTATOR);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        level.setWeatherParameters(100000, 0, false, false);
        p.teleportTo(level, 0, Y + 9, -20, 0, 28);
        for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) {
            set(level, x, -2, z, Blocks.DIRT.defaultBlockState());
            set(level, x, -1, z, Math.abs(x) <= 1 || Math.abs(z) <= 1 ? Blocks.DIRT_PATH.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
            for (int y = 0; y < 5; y++) set(level, x, y, z, Blocks.AIR.defaultBlockState());
        }
        house(level, -15, 7, true);
        house(level, 9, 7, true);
        house(level, -15, -13, false);
        house(level, 9, -13, false);
        set(level, 4, 0, 5, Blocks.CAMPFIRE.defaultBlockState());
        for (int i = 0; i < 5; i++) {
            set(level, 4 + i, -1, -5, Blocks.FARMLAND.defaultBlockState());
            set(level, 4 + i, 0, -5, Blocks.WHEAT.defaultBlockState());
            set(level, 4 + i, -1, -6, Blocks.WATER.defaultBlockState());
            set(level, -4 - i, 0, -5, i % 2 == 0 ? Blocks.POPPY.defaultBlockState() : Blocks.CORNFLOWER.defaultBlockState());
        }
        set(level, -4, 0, 5, Blocks.BOOKSHELF.defaultBlockState());
        set(level, -6, 0, 5, Blocks.BARREL.defaultBlockState());
    }

    /** Тесный дом 6×6 с двумя кроватями и дверью к площади: как у Батыра — проходы в один блок. */
    private static void house(ServerLevel level, int x0, int z0, boolean south) {
        for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) {
            boolean wall = x == 0 || z == 0 || x == 6 || z == 6;
            set(level, x0 + x, -1, z0 + z, Blocks.OAK_PLANKS.defaultBlockState());
            for (int y = 0; y < 3; y++) if (wall) set(level, x0 + x, y, z0 + z, (y == 1 && (x == 3 || z == 3) ? Blocks.GLASS : Blocks.SPRUCE_PLANKS).defaultBlockState());
        }
        int door = south ? 0 : 6;
        BlockState d = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, south ? Direction.SOUTH : Direction.NORTH);
        set(level, x0 + 3, 0, z0 + door, d);
        set(level, x0 + 3, 1, z0 + door, d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int bx : new int[]{1, 5}) {
            BlockState bed = Blocks.LIGHT_GRAY_BED.defaultBlockState().setValue(BedBlock.FACING, south ? Direction.SOUTH : Direction.NORTH);
            int foot = south ? 4 : 2, head = south ? 5 : 1;
            set(level, x0 + bx, 0, z0 + foot, bed.setValue(BedBlock.PART, BedPart.FOOT));
            set(level, x0 + bx, 0, z0 + head, bed.setValue(BedBlock.PART, BedPart.HEAD));
        }
    }
}
