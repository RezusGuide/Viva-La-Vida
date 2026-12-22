package dev.rezus.vivacore.client;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.builder.BuilderItems;
import dev.rezus.vivacore.builder.Paper;
import dev.rezus.vivacore.builder.Papers;
import dev.rezus.vivacore.home.HomeData;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * Только для разработки: бумаги строителя. Кадры: -PvivaDevAction=paper -PvivaDevShots=120,150,180,210,240,270,300,330,360.
 * Бланк и заявки открываются настоящими пакетами, сам игрок на время сцены — строитель.
 */
final class PaperDevScene {
    private PaperDevScene() {}

    private static final String LONG = "Ходил по дому до вечера. В мастерской пахнет маслом, в спальне сеном, и запахи не ссорятся. "
            + "У печки нашёлся тёплый угол, там и задремал. Проснулся, когда сели ужинать. Мне тоже положили.";

    static void tick(Minecraft mc, MinecraftServer server, int t) {
        switch (t) {
            case 40 -> server.execute(() -> {
                var p = server.getPlayerList().getPlayer(mc.player.getUUID());
                VivaConfig.BUILDER_NICKS.set(List.of(p.getGameProfile().getName()));
                HomeData homes = HomeData.get(server);
                for (String n : new String[] {"Alex", "Steve", "Mila", "Tim_Redstone", "LongestNickname1"}) homes.rememberName(UUID.nameUUIDFromBytes(n.getBytes()), n);
                var src = p.createCommandSourceStack().withPermission(4);
                for (String c : new String[] {"viva admin stage set 2", "kill @e[type=!player]", "gamemode creative @s", "time set noon", "gamerule doDaylightCycle false",
                        "execute positioned over world_surface run tp @s ~ ~ ~", "execute at @s run fill ~-4 ~-1 ~-4 ~4 ~4 ~4 oak_planks hollow",
                        "execute at @s run setblock ~-1 ~ ~2 red_bed[facing=south,part=foot]", "execute at @s run setblock ~-1 ~ ~3 red_bed[facing=south,part=head]",
                        "execute at @s run setblock ~3 ~ ~3 lantern", "execute at @s run setblock ~-3 ~ ~3 lantern", "execute at @s run tp @s ~ ~ ~ 0 5"}) {
                    server.getCommands().performPrefixedCommand(src, c);
                }
                dev.rezus.vivacore.builder.PapersData.get(server).devSeen(List.of("Alex", "Mila"));
                p.getInventory().clearContent();
                p.getInventory().add(new ItemStack(BuilderItems.BLANK.get()));
                p.getInventory().add(new ItemStack(BuilderItems.STAMP.get()));
                p.getInventory().add(Papers.stack(paper(true, 63)));
                p.getInventory().add(Papers.stack(paper(false, 9)));
                p.setRespawnPosition(p.level().dimension(), p.blockPosition().offset(-1, 0, 3), 0, true, false);
                dev.rezus.vivacore.builder.Requests.moveIn(server, p, net.minecraft.core.GlobalPos.of(p.level().dimension(), p.blockPosition().offset(300, 0, 40)));
                dev.rezus.vivacore.builder.Requests.home(p);
            });
            case 60 -> view(mc, 2);
            case 100 -> PaperClient.read(paper(true, 63));
            case 130 -> PaperClient.read(new Paper(2, Paper.Kind.HOME, Component.translatable("vivacore.paper.home.name.none"), List.of("Tim_Redstone"), 0b001101, LONG, true));
            case 160 -> PaperClient.read(paper(false, 9));
            case 190 -> {
                mc.setScreen(null);
                mc.player.getInventory().selected = 0;
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND); // бланк в первой ячейке
            }
            case 220 -> view(mc, 3);
            case 250 -> PaperClient.read(paper(true, 63));
            case 280 -> net.neoforged.neoforge.network.PacketDistributor.sendToServer(new dev.rezus.vivacore.builder.BuilderNetwork.Go(0));
            case 310 -> PaperClient.read(new Paper(3, Paper.Kind.BUILDING, Component.literal("Таверна"), List.of("Alex", "Steve", "Mila"), 0b11011, "#joke.4", true));
            case 340 -> server.execute(() -> {
                var p = server.getPlayerList().getPlayer(mc.player.getUUID());
                var at = p.blockPosition().offset(0, 1, 3);
                for (int i = 0; i < 2; i++) {
                    var stack = Papers.stack(paper(i == 0, 63));
                    p.setItemInHand(InteractionHand.MAIN_HAND, stack);
                    var wall = at.offset(i, 0, 1);
                    var got = stack.useOn(new net.minecraft.world.item.context.UseOnContext(p, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
                            net.minecraft.world.phys.Vec3.atCenterOf(wall), net.minecraft.core.Direction.NORTH, wall, false)));
                    dev.rezus.vivacore.VivaCore.LOGGER.info("Viva Core: бумага на стену {}: {} знание {}, защита {}, стоит ли {}, {} → {}", wall, got, dev.rezus.vivacore.knowledge.KnowledgeAccess.allowed(p, BuilderItems.PAPER_BLOCK.get()),
                            dev.rezus.vivacore.protection.SiteProtection.isProtected(p.level(), wall.north()), p.level().getBlockState(wall), stack, p.level().getBlockState(wall.north()));
                }
            });
            case 345 -> mc.setScreen(null);
            default -> { }
        }
    }

    private static Paper paper(boolean stamped, int marks) {
        return new Paper(1, Paper.Kind.HOME, Component.literal("Нора под холмом"), List.of("Alex", "Steve"), marks, stamped ? "#praise.2" : "#fix.4", stamped);
    }

    private static void view(Minecraft mc, int scale) {
        mc.getWindow().setWindowed(1280, 720);
        mc.options.guiScale().set(scale);
        mc.resizeDisplay();
    }
}
