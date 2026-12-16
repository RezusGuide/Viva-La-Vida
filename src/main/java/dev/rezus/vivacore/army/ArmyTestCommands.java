package dev.rezus.vivacore.army;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import dev.rezus.vivacore.VivaConfig;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * /viva test … — проверки армии (номера в «09 Тесты» нет — ArmyTestCommandGameTests):
 * <ul>
 *   <li>{@code army <игрок> <сколько> [машина]} — отряд на поверхности в army.test.distance от игрока, знает, где он
 *       (метка на test.markSeconds, даже если игрок под землёй), и идёт к нему; с ним — дрон-наводчик;</li>
 *   <li>{@code spotter <игрок>} — дрон-наводчик над игроком;</li>
 *   <li>{@code seismic <игрок>} — сейсмодатчик на поверхности над игроком;</li>
 *   <li>{@code clear [радиус]} — убрать все машины (и ОРИОНа, и заражённые) вокруг.</li>
 * </ul>
 */
public final class ArmyTestCommands {
    private ArmyTestCommands() {}

    private static final DynamicCommandExceptionType NO_MACHINE =
            new DynamicCommandExceptionType(id -> Component.translatable("vivacore.army.test.no_machine", id));

    public static LiteralArgumentBuilder<CommandSourceStack> army() {
        return Commands.literal("army").then(Commands.argument("player", EntityArgument.player())
                .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                        .executes(ctx -> army(ctx, null))
                        .then(Commands.argument("machine", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(MachineType.values()).map(t -> t.id), b))
                                .executes(ctx -> army(ctx, StringArgumentType.getString(ctx, "machine"))))));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> spotter() {
        return Commands.literal("spotter").then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
            ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
            SpotterDrone d = spawnSpotter(p);
            ctx.getSource().sendSuccess(() -> Component.translatable(d != null ? "vivacore.army.test.spotter" : "vivacore.army.test.failed",
                    p.getGameProfile().getName()), true);
            return d != null ? 1 : 0;
        }));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> seismic() {
        return Commands.literal("seismic").then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
            ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
            ServerLevel level = p.serverLevel();
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.blockPosition());
            BlockPos at = Seismic.place(level, top);
            ctx.getSource().sendSuccess(() -> at != null
                    ? Component.translatable("vivacore.army.test.seismic", at.getX(), at.getY(), at.getZ())
                    : Component.translatable("vivacore.army.test.failed", p.getGameProfile().getName()), true);
            return at != null ? 1 : 0;
        }));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> clear() {
        return Commands.literal("clear").executes(ctx -> clear(ctx.getSource(), 256))
                .then(Commands.argument("radius", DoubleArgumentType.doubleArg(1, 4096))
                        .executes(ctx -> clear(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "radius"))));
    }

    private static int clear(CommandSourceStack src, double r) {
        ServerLevel level = src.getLevel();
        Vec3 c = src.getPosition();
        int n = 0;
        for (OrionMachine m : level.getEntitiesOfClass(OrionMachine.class, new AABB(c, c).inflate(r))) {
            m.discard();
            n++;
        }
        for (OrionProjectile p : level.getEntitiesOfClass(OrionProjectile.class, new AABB(c, c).inflate(r))) p.discard();
        int count = n;
        src.sendSuccess(() -> Component.translatable("vivacore.army.test.cleared", count), true);
        return n;
    }

    private static int army(CommandContext<CommandSourceStack> ctx, @Nullable String machine) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
        int count = IntegerArgumentType.getInteger(ctx, "count");
        MachineType only = null;
        if (machine != null) {
            only = MachineType.byId(machine);
            if (only == null) throw NO_MACHINE.create(machine);
        }
        List<OrionMachine> squad = spawnSquad(p, count, only);
        if (VivaConfig.testSpotter() && !squad.isEmpty()) spawnSpotter(p);
        int n = squad.size();
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.army.test.army", n, p.getGameProfile().getName()), true);
        return n;
    }

    /** Отряд на поверхности вокруг игрока (дугой со стороны его взгляда), метка на игрока. */
    public static List<OrionMachine> spawnSquad(ServerPlayer p, int count, @Nullable MachineType only) {
        ServerLevel level = p.serverLevel();
        List<? extends String> squadIds = VivaConfig.testSquad();
        List<OrionMachine> out = new ArrayList<>();
        int ticks = VivaConfig.testMarkSeconds() * 20;
        for (int i = 0; i < count; i++) {
            MachineType t = only;
            if (t == null) {
                t = squadIds.isEmpty() ? MachineType.INFANTRY_LIGHT : MachineType.byId(squadIds.get(i % squadIds.size()));
                if (t == null) t = MachineType.INFANTRY_LIGHT;
            }
            OrionMachine m = spawnSurface(level, p, t, i, count);
            if (m == null) continue;
            m.mark(p, ticks);
            out.add(m);
        }
        return out;
    }

    /** Машина на поверхности на test.distance от игрока; i из n — место на дуге 120°. */
    @Nullable
    static OrionMachine spawnSurface(ServerLevel level, ServerPlayer p, MachineType t, int i, int n) {
        double dist = VivaConfig.testDistance();
        double base = (p.getYRot() + 90) * Mth.DEG_TO_RAD; // перед игроком
        for (int attempt = 0; attempt < 16; attempt++) {
            double spread = n <= 1 ? 0 : (i / (double) (n - 1) - 0.5) * Math.toRadians(120);
            double a = base + spread + (attempt == 0 ? 0 : (level.random.nextDouble() - 0.5) * 1.2);
            double d = dist + (attempt == 0 ? 0 : (level.random.nextDouble() - 0.5) * 10);
            double x = p.getX() + Math.cos(a) * d, z = p.getZ() + Math.sin(a) * d;
            BlockPos column = BlockPos.containing(x, 0, z);
            if (!level.hasChunkAt(column)) continue;
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
            double y = ground + (t.movement == MachineType.Movement.FLYING ? VivaConfig.armyPatrolHeight() + 2 : 0);
            BlockPos at = BlockPos.containing(x, y, z);
            if (!level.getFluidState(at.below()).isEmpty()) continue;
            AABB box = net.minecraft.world.entity.EntityDimensions.scalable((float) VivaConfig.machineHitboxWidth(t),
                    (float) VivaConfig.machineHitboxHeight(t)).makeBoundingBox(x, y, z);
            if (!level.noCollision(box)) continue;
            OrionMachine m = ArmyEntities.type(t).create(level);
            if (m == null) return null;
            float face = (float) (Mth.atan2(p.getZ() - z, p.getX() - x) * Mth.RAD_TO_DEG) - 90f;
            m.moveTo(x, y, z, face, 0f);
            m.setYHeadRot(face);
            m.setYBodyRot(face);
            m.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.COMMAND, null);
            level.addFreshEntity(m);
            return m;
        }
        return null;
    }

    /** Дрон-наводчик над игроком (или над поверхностью над ним). */
    @Nullable
    public static SpotterDrone spawnSpotter(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        SpotterDrone d = (SpotterDrone) ArmyEntities.type(MachineType.SPOTTER_DRONE).create(level);
        if (d == null) return null;
        Vec3 at = SpotterDrone.hoverPoint(level, p, 0).add(0, 4, 0);
        d.moveTo(at.x, at.y, at.z, 0, 0);
        d.finalizeSpawn(level, level.getCurrentDifficultyAt(p.blockPosition()), MobSpawnType.COMMAND, null);
        d.watch(p);
        level.addFreshEntity(d);
        return d;
    }
}
