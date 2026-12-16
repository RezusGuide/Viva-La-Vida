package dev.rezus.vivacore.client;

import dev.rezus.vivacore.VivaCore;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Только для разработки: сцена задачи 12 для {@link DevScreenshots}. Действия идут настоящими пакетами клиента. */
final class KnowledgeDevScene {
    private KnowledgeDevScene() {}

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

    static void tick(Minecraft mc, MinecraftServer server, int t) {
        switch (t) {
            case 40 -> server(mc, server, p -> {
                // ровная площадка высоко над землёй: вид без леса и мобов
                var base = p.blockPosition().atY(150);
                for (int x = -6; x <= 6; x++) {
                    for (int z = -3; z <= 12; z++) p.serverLevel().setBlockAndUpdate(base.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                }
                // печь и корова прошлого запуска: иначе печь изучается взглядом раньше нужного кадра
                p.serverLevel().setBlockAndUpdate(base.offset(0, 0, 4), Blocks.AIR.defaultBlockState());
                p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class,
                        new net.minecraft.world.phys.AABB(base).inflate(12)).forEach(net.minecraft.world.entity.Entity::discard);
                p.setGameMode(GameType.SURVIVAL);
                p.teleportTo(p.serverLevel(), base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0, 20);
                command(p, "time set noon");
                command(p, "weather clear");
                command(p, "viva admin stage set 1");
                command(p, "viva admin knowledge revoke @p all");
                p.getInventory().clearContent();
                Item[] items = {Items.CRAFTING_TABLE, Items.IRON_SWORD, Items.DIRT, Items.TORCH, Items.APPLE};
                for (int i = 0; i < items.length; i++) p.getInventory().setItem(i, new ItemStack(items[i]));
                p.getInventory().setItem(13, new ItemStack(Items.IRON_CHESTPLATE));
                p.getInventory().setItem(14, new ItemStack(Items.STICK, 8));
            });
            case 80 -> mc.player.getInventory().selected = 1;
            case 90 -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            case 110 -> mc.setScreen(new InventoryScreen(mc.player) {
                @Override
                public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
                    // «мышь» над железным нагрудником (слот 13: вторая строка сетки)
                    super.render(g, leftPos + 8 + 4 * 18 + 8, topPos + 84 + 8, partial);
                }
            });
            case 135 -> mc.setScreen(null);
            case 136 -> mc.player.getInventory().selected = 2;
            case 145 -> server(mc, server, p ->
                    p.serverLevel().setBlockAndUpdate(p.blockPosition().offset(0, 0, 4), Blocks.FURNACE.defaultBlockState()));
            case 150 -> server(mc, server, p -> {
                // корова рядом — для вида; взгляд на печь
                var cow = EntityType.COW.create(p.serverLevel());
                cow.setNoAi(true);
                cow.setPos(p.getX() + 2.5, p.getY(), p.getZ() + 5);
                p.serverLevel().addFreshEntity(cow);
            });
            case 225 -> mc.player.getInventory().selected = 0;
            case 230 -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            case 245 -> VivaCore.LOGGER.info("Viva Core: dev-сцена знаний закончена");
            default -> { }
        }
    }
}
