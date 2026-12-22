package dev.rezus.vivacore.village.npc.client;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.npc.Emotion;
import dev.rezus.vivacore.village.npc.Resident;
import dev.rezus.vivacore.village.npc.Residents;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Только для разработки: жители в ряд на площадке в небе. {@code runClient -PvivaQuickPlay=<мир> -PvivaDevAction=residents
 * -PvivaDevShots=120,170,220,270,320,370,420,470,500}: все спереди, четвёрки, все сзади, староста, все ночью, чувства. Снимки делает {@code DevScreenshots}.
 */
@EventBusSubscriber(modid = VivaCore.MOD_ID, value = Dist.CLIENT)
final class ResidentDevScene {
    private ResidentDevScene() {}

    private static final boolean ON = Boolean.getBoolean("vivacore.devScreenshots") && "residents".equals(System.getProperty("vivacore.devAction"));
    private static final List<String> ROW = List.of("fisher", "counter", "grumbler", "gardener", "elder", "painter", "reader", "trader");
    private static final int Y = 150;
    private static final double STEP = 1.7;
    private static int t;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON || mc.level == null || mc.player == null || mc.getSingleplayerServer() == null) return;
        if (mc.screen != null && !(mc.screen instanceof ReceivingLevelScreen)) mc.setScreen(null); // мод кота при входе спрашивает имя
        if (t == 0 && mc.screen != null) return;
        mc.options.hideGui = true;
        switch (++t) {
            case 30 -> {
                mc.getWindow().setWindowed(1280, 720);
                mc.options.fov().set(50);
                server(mc, ResidentDevScene::build);
            }
            case 90 -> look(mc, 0, 9.5, 0.2, 0, 6);
            case 140 -> look(mc, 3.4, 5.2, 0, 0, 5);
            case 190 -> look(mc, -3.4, 5.2, 0, 0, 5);
            case 240 -> look(mc, 0, -9.5, 0.2, 180, 6);
            case 290 -> look(mc, -0.85, 3.2, 0.1, 0, 3);
            case 340 -> {
                server(mc, (level, p) -> level.setDayTime(16000));
                look(mc, 0, 9.5, 0.2, 0, 6);
            }
            case 380 -> server(mc, (level, p) -> { // чувства: у каждого своё, как у Бори — 0 обычный … 5 отдыхает
                level.setDayTime(3000);
                Emotion[] all = Emotion.values();
                List<? extends Entity> row = level.getEntities((Entity) null, new AABB(-20, Y - 5, -20, 20, Y + 10, 20), x -> x instanceof Resident);
                for (Entity one : row) {
                    int i = (int) Math.floor((0.5 - one.getX()) / STEP + 3.5 + 0.5);
                    ((Resident) one).feel(all[Math.floorMod(i, all.length)], 600);
                }
            });
            case 390 -> look(mc, 0, 6.5, 0.2, 0, 6);
            case 440 -> look(mc, -0.85, 3.0, 0.1, 0, 3);
            case 480 -> server(mc, (level, p) -> { // Р3: облачка — у каждого своё приветствие (шот на 500)
                for (Entity one : level.getEntities((Entity) null, new AABB(-20, Y - 5, -20, 20, Y + 10, 20), x -> x instanceof Resident)) {
                    Resident r = (Resident) one;
                    if (ROW.indexOf(r.who()) % 3 != 0) continue; // говорят не все разом — как в игре, у каждого пауза
                    r.say("vivacore.resident." + r.who() + (r.who().equals("elder") ? ".place.elder" : ".hello.1"));
                }
                look(mc, 0, 7.5, 0.6, 0, 3);
            });
            case 520 -> server(mc, (level, p) -> { // Р5: новые жители — люди и демоны (снимки 560 спереди, 600 сзади, 640 вблизи)
                for (Entity old : level.getEntities((Entity) null, new AABB(-20, Y - 5, -20, 20, Y + 10, 20), x -> x instanceof Resident)) old.discard();
                List<String> news = NEWS.stream().filter(Residents.ids()::contains).toList();
                for (int i = 0; i < news.size(); i++) {
                    Residents.spawn(level, news.get(i), new Vec3(0.5 + ((news.size() - 1) / 2.0 - i) * STEP, Y - 0.06, 0.5), 180).setNoAi(true);
                }
                look(mc, 0, 5.5, 0.2, 0, 4);
            });
            case 580 -> look(mc, 0, -5.5, 0.2, 180, 4);
            case 620 -> { // живые глаза вблизи: устал — веко наполовину, сердит — прищур, спокоен — смотрит на игрока
                server(mc, (level, p) -> {
                    for (Entity one : level.getEntities((Entity) null, new AABB(-20, Y - 5, -20, 20, Y + 10, 20), x -> x instanceof Resident)) {
                        Resident r = (Resident) one;
                        r.feel(switch (r.who()) { case "barley", "sedge", "clover" -> Emotion.TIRED; case "cinder", "dawn" -> Emotion.ANGRY; default -> Emotion.NONE; }, 600);
                    }
                });
                look(mc, -0.85, 2.4, 0.3, 0, 3);
            }
            default -> { }
        }
    }

    private static final List<String> NEWS = List.of("trail", "dawn", "clover"); // показываем последних: люди и демоны уже утверждены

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

    private static void build(ServerLevel level, ServerPlayer p) {
        p.setGameMode(GameType.SPECTATOR);
        level.setDayTime(3000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.setWeatherParameters(100000, 0, false, false);
        p.teleportTo(level, 0.5, Y, -9, 0, 6);
        for (BlockPos b : BlockPos.betweenClosed(-12, Y - 1, -4, 12, Y - 1, 4)) {
            level.setBlockAndUpdate(b, Math.abs(b.getZ()) <= 1 ? Blocks.DIRT_PATH.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
        }
        for (Entity e : level.getEntities((Entity) null, new AABB(-20, Y - 5, -20, 20, Y + 10, 20), x -> x instanceof Resident)) e.discard();
        for (int i = 0; i < ROW.size(); i++) {
            Residents.spawn(level, ROW.get(i), new Vec3(0.5 + (3.5 - i) * STEP, Y - 0.06, 0.5), 180).setNoAi(true);
        }
        VivaCore.LOGGER.info("Viva Core: жители на площадке, файлов {}", Residents.ids().size());
    }

    /** Камера: x вбок (влево от зрителя), dist к северу от ряда. */
    private static void look(Minecraft mc, double x, double dist, double up, float yaw, float pitch) {
        server(mc, (level, p) -> p.teleportTo(level, 0.5 + x, Y + up, 0.5 - dist, yaw, pitch));
    }
}
