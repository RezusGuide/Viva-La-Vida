package dev.rezus.vivacore.client;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.knowledge.Tablet;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Только для разработки: экран планшета при разных окнах и масштабах (задача 13). Экран открывается настоящим пакетом.
 * Кадры: {@code -PvivaDevAction=tablet -PvivaDevShots=95,125,155,185,215,245,275,303,319,360,390,420,450,480,505,540,570,600,630,660,690,720}.
 */
final class TabletDevScene {
    private TabletDevScene() {}

    private static void server(Minecraft mc, MinecraftServer server, Consumer<ServerPlayer> body) {
        var id = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) body.accept(p);
        });
    }

    private static void command(ServerPlayer p, String command) {
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4).withSuppressedOutput(), command);
    }

    private static void view(Minecraft mc, int w, int h, int scale) {
        mc.getWindow().setWindowed(w, h);
        mc.options.guiScale().set(scale);
        mc.resizeDisplay();
    }

    private static void screen(Minecraft mc, Consumer<TabletScreen> body) {
        if (mc.screen instanceof TabletScreen s) body.accept(s);
        else VivaCore.LOGGER.error("Viva Core: dev-сцена планшета — экран не открыт: {}", mc.screen);
    }

    private static void check(String what, boolean ok) {
        VivaCore.LOGGER.info("Viva Core: проверка планшета: {} — {}", what, ok ? "да" : "НЕТ");
    }

    private static void log(Minecraft mc) {
        VivaCore.LOGGER.info("Viva Core: окно {}×{}, масштаб {}, GUI {}×{}", mc.getWindow().getWidth(), mc.getWindow().getHeight(),
                mc.getWindow().getGuiScale(), mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
    }

    static void tick(Minecraft mc, MinecraftServer server, int t) {
        switch (t) {
            case 40 -> server(mc, server, p -> {
                command(p, "time set noon");
                VivaCore.LOGGER.info("Viva Core: режим игрока в этом мире: {}", p.gameMode.getGameModeForPlayer());
                command(p, "gamemode creative @s"); // наблюдателю ПКМ не работает
                command(p, "viva admin stage set 2");
                command(p, "viva admin zhiva state @p implanted");
                p.getInventory().clearContent();
                p.setData(VivaRegistries.KNOWLEDGE_PROGRESS, new dev.rezus.vivacore.knowledge.KnowledgeProgress());
                command(p, "viva admin knowledge revoke @p all");
                for (String id : new String[] {"crafting_table", "torch", "furnace", "stone_tools", "cow", "bread", "iron_tools", "bucket"}) {
                    command(p, "viva admin knowledge grant @p " + id);
                }
                // щит: доски есть, железа ещё нет — «найдено 1 из 2»
                p.getInventory().add(new ItemStack(Items.OAK_PLANKS));
                p.getInventory().add(new ItemStack(VivaRegistries.TABLET.get()));
            });
            case 80 -> view(mc, 1280, 720, 2);
            case 85 -> net.minecraft.client.KeyMapping.click(TabletClient.KEY.getKey()); // как нажатие O
            case 105 -> screen(mc, s -> {
                s.devSelect("stone_tools");
                s.devNote("Кирка — для железа");
            });
            case 130 -> {
                view(mc, 1280, 720, 4); // Minecraft сам уменьшит до 3: меньше 320×240 экран не бывает
                screen(mc, s -> s.devSelect("iron_armor"));
            }
            case 160 -> {
                view(mc, 1280, 720, 2);
                screen(mc, s -> s.devSearch("желез"));
            }
            case 190 -> TabletClient.request(Tablet.PAGE_TRIAL);
            case 220 -> {
                view(mc, 1920, 1080, 4);
                TabletClient.request("stone_tools");
            }
            case 250 -> {
                view(mc, 960, 720, 3); // самый тесный экран: 320×240
                TabletClient.request("iron_tools");
            }
            case 278 -> {
                view(mc, 1280, 720, 2);
                server(mc, server, p -> command(p, "viva admin zhiva state @p revealed"));
            }
            case 280 -> TabletClient.request(Tablet.PAGE_ZHIVA);
            case 365 -> TabletClient.request("stone_tools");
            case 395 -> {
                view(mc, 960, 720, 3);
                TabletClient.request(Tablet.PAGE_ZHIVA);
            }
            case 425 -> {
                view(mc, 1280, 720, 3);
                mc.setScreen(new InventoryScreen(mc.player));
            }
            // щелчок по «Вы изучили: [Факел]» в чате — та же команда от имени игрока; потом кнопка «Рецепты»
            case 455 -> mc.player.connection.sendUnsignedCommand("viva knowledge open torch");
            case 482 -> KnowledgeClient.showRecipes(java.util.List.of(new ItemStack(Items.TORCH)));
            case 510 -> mc.screen.onClose();
            case 512 -> check("из рецептов JEI — назад в планшет", mc.screen instanceof TabletScreen);
            case 515 -> {
                view(mc, 2560, 1440, 2);
                screen(mc, s -> s.mouseScrolled(s.width / 2.0 - 150, s.height / 2.0, 0, -50)); // список до конца: будущие стадии
            }
            case 545 -> {
                view(mc, 1280, 720, 2);
                mc.setScreen(null);
                mc.player.getInventory().selected = 1;
            }
            case 547 -> mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
            case 555 -> {
                check("ПКМ планшетом", mc.screen instanceof TabletScreen);
                screen(mc, s -> check("щелчок по знанию", s.mouseClicked(s.width / 2.0 - 180, s.height / 2.0 - 20, 0)));
            }
            case 575 -> screen(mc, s -> s.keyPressed(TabletClient.KEY.getKey().getValue(), 0, 0));
            case 577 -> check("O закрывает планшет", mc.screen == null);
            // три раздела (часть Б): встреча-силуэт, подвиг со счётом, испытание стадии 3 со стержнями
            case 580 -> {
                view(mc, 960, 720, 3);
                server(mc, server, p -> {
                    command(p, "viva admin stage set 3");
                    p.getStats().setValue(p, net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.BOAT_ONE_CM), 124050);
                });
            }
            case 585 -> TabletClient.request("ghast");
            case 610 -> TabletClient.request("feat_boat");
            case 640 -> {
                view(mc, 1280, 720, 2);
                TabletClient.request("feat_boat");
            }
            case 670 -> TabletClient.request("ghast");
            case 700 -> TabletClient.request("");
            case 710 -> screen(mc, s -> {
                s.devFold(1);
                s.devFold(2);
            });
            // метки «Деревня», «Лаборатория», «Третий трюм» (стадия 4): обычный и самый тесный экран
            case 730 -> server(mc, server, p -> {
                command(p, "viva admin village set");
                command(p, "viva admin stage set 4");
                dev.rezus.vivacore.stage.Milestones.check(p);
            });
            case 735 -> TabletClient.request("");
            case 770 -> {
                view(mc, 960, 720, 3);
                TabletClient.request("");
            }
            default -> { }
        }
        if (t >= 90 && t % 30 == 5) log(mc);
    }
}
