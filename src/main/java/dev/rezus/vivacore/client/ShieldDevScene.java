package dev.rezus.vivacore.client;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import dev.rezus.vivacore.shield.ShieldRegistry;
import dev.rezus.vivacore.shield.ShieldTier;
import dev.rezus.vivacore.stage.ServerStage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Только для разработки: вид щита (задача 19, п. 4) для {@link DevScreenshots}
 * ({@code -PvivaDevAction=shield -PvivaDevShots=108,118,150,300,345}): средний щит на творческом моторе — луч растёт,
 * герб выпрыгивает, полный вид; издали — малый щит рядом нагревается (300) и перегревается (345).
 */
final class ShieldDevScene {
    private ShieldDevScene() {}

    private static BlockPos pos;

    private static void server(Minecraft mc, MinecraftServer server, java.util.function.Consumer<ServerPlayer> body) {
        var id = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) body.accept(p);
        });
    }

    /** Площадка 3×3 из стекла под ногами камеры. */
    private static void stand(ServerLevel l, BlockPos at) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) l.setBlock(at.offset(x, 0, z), Blocks.GLASS.defaultBlockState(), 3);
    }

    private static void heat(ServerLevel l, BlockPos at, double raw) {
        if (l.getBlockEntity(at) instanceof dev.rezus.vivacore.shield.ShieldBlockEntity be) be.addHeat(raw);
    }

    private static void speed(ServerLevel l, int rpm) {
        if (l.getBlockEntity(pos) instanceof CreativeMotorBlockEntity m) m.generatedSpeed.setValue(rpm);
    }

    static void tick(Minecraft mc, MinecraftServer server, int t) {
        switch (t) {
            // подальше от отсека на спавне: сначала прыжок, чтобы чанки загрузились
            case 30 -> server(mc, server, p -> p.teleportTo(p.serverLevel(), p.getX() + 90, 160, p.getZ() + 40, 180f, 0f));
            case 60 -> server(mc, server, p -> {
                ServerLevel l = p.serverLevel();
                ServerStage.set(server, 5);
                l.setDayTime(18000);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, -1, 0, false, false));
                // сцена в небе: луч, герб и стена на фоне неба
                pos = new BlockPos(p.getBlockX(), 150, p.getBlockZ());
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) l.setBlock(pos.offset(x, -1, z), Blocks.POLISHED_ANDESITE.defaultBlockState(), 3);
                var motor = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:creative_motor"));
                l.setBlock(pos, motor.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
                stand(l, pos.offset(0, 1, 14));
                p.teleportTo(l, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 14.5, 180f, -28f);
            });
            case 100 -> server(mc, server, p -> {
                ServerLevel l = p.serverLevel();
                l.setBlock(pos.above(), ShieldRegistry.BLOCKS.get(ShieldTier.MEDIUM).get().defaultBlockState(), 3);
                speed(l, 64);
            });
            case 210 -> server(mc, server, p -> {
                stand(p.serverLevel(), pos.offset(0, 25, 78));
                p.teleportTo(p.serverLevel(), pos.getX() + 0.5, pos.getY() + 26, pos.getZ() + 78.5, 180f, 16f);
            });
            // перегрев (задача 20): малый щит рядом со средним, нагрев 80 % → краснеет, ещё → перегрев и мигание
            case 230 -> server(mc, server, p -> {
                ServerLevel l = p.serverLevel();
                BlockPos small = pos.east(20);
                var motor = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:creative_motor"));
                l.setBlock(small, motor.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
                l.setBlock(small.above(), ShieldRegistry.BLOCKS.get(ShieldTier.SMALL).get().defaultBlockState(), 3);
                if (l.getBlockEntity(small) instanceof CreativeMotorBlockEntity m) m.generatedSpeed.setValue(64);
            });
            case 270 -> server(mc, server, p -> heat(p.serverLevel(), pos.east(20).above(), 85));
            case 330 -> server(mc, server, p -> heat(p.serverLevel(), pos.east(20).above(), 40));
            default -> { }
        }
    }
}
