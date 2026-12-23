package dev.rezus.vivacore.project;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.knowledge.ItemStages;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

/** /viva admin project place | remove | status | skip | launch | reset | rods [число] (испытание стадии 3, 21.12). */
public final class ProjectCommands {
    private ProjectCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("project")
                .requires(src -> src.hasPermission(VivaConfig.homeCommandPermission()))
                .then(Commands.literal("place").executes(ProjectCommands::place))
                .then(Commands.literal("remove").executes(ProjectCommands::remove))
                .then(Commands.literal("status").executes(ProjectCommands::status))
                .then(Commands.literal("skip").executes(ctx -> { // закончить текущую фазу
                    MinecraftServer server = ctx.getSource().getServer();
                    ProjectData d = ProjectData.get(server);
                    String phase = Project.current(d);
                    if (phase != null) Project.phases().get(phase).forEach(d::fill);
                    return status(ctx);
                }))
                .then(Commands.literal("launch").executes(ctx -> {
                    if (Project.launch(ctx.getSource().getServer(), null)) return 1;
                    ctx.getSource().sendFailure(Component.translatable("vivacore.project.command.not_ready"));
                    return 0;
                }))
                .then(Commands.literal("rods").executes(ctx -> {
                    MinecraftServer server = ctx.getSource().getServer();
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.rods.command", RodTrial.have(server), RodTrial.need(),
                            dev.rezus.vivacore.knowledge.StageTrial.percent(server, RodTrial.STAGE), VivaConfig.knowledgeTrialPercent(RodTrial.STAGE)), false);
                    return RodTrial.have(server);
                }).then(Commands.argument("count", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0)).executes(ctx -> {
                    MinecraftServer server = ctx.getSource().getServer();
                    RodTrial.set(server, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "count"));
                    RodTrial.advanceIfReady(server);
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.rods.command", RodTrial.have(server), RodTrial.need(),
                            dev.rezus.vivacore.knowledge.StageTrial.percent(server, RodTrial.STAGE), VivaConfig.knowledgeTrialPercent(RodTrial.STAGE)), true);
                    return 1;
                })))
                .then(Commands.literal("reset").executes(ctx -> {
                    ProjectData.get(ctx.getSource().getServer()).reset();
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.project.command.reset"), true);
                    return 1;
                }));
    }

    private static int place(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        BlockPos at = p.blockPosition().relative(p.getDirection(), 2);
        if (!p.level().getBlockState(at).canBeReplaced()) {
            ctx.getSource().sendFailure(Component.translatable("vivacore.orders.command.busy", at.getX(), at.getY(), at.getZ()));
            return 0;
        }
        p.level().setBlockAndUpdate(at, ProjectTerminalBlock.BLOCK.get().defaultBlockState()
                .setValue(ProjectTerminalBlock.FACING, p.getDirection().getOpposite()));
        if (p.level() == p.server.overworld()) {
            ProjectData d = ProjectData.get(p.server);
            d.terminal = at.immutable();
            d.setDirty();
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.project.command.placed", at.getX(), at.getY(), at.getZ()), true);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        if (!(p.pick(8, 1, false) instanceof BlockHitResult hit) || !p.level().getBlockState(hit.getBlockPos()).is(ProjectTerminalBlock.BLOCK.get())) {
            ctx.getSource().sendFailure(Component.translatable("vivacore.project.command.look"));
            return 0;
        }
        p.level().setBlockAndUpdate(hit.getBlockPos(), Blocks.AIR.defaultBlockState());
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.project.command.removed"), true);
        return 1;
    }

    /** Прогресс по строкам; закрытые на стадии 4 требования — с пометкой. */
    private static int status(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        ProjectData d = ProjectData.get(server);
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.project.command.mode", VivaConfig.projectMode().name(),
                Component.translatable(d.launched ? "vivacore.project.command.launched" : "vivacore.project.command.going")), false);
        Project.phases().forEach((phase, needs) -> {
            for (Project.Need n : needs) {
                Component row = Component.translatable("vivacore.project.command.row", Component.translatable("vivacore.project.phase." + phase), n.item(), d.have(n), n.count());
                ctx.getSource().sendSuccess(() -> stage(server, n) <= Project.STAGE ? row
                        : row.copy().append(Component.translatable("vivacore.project.command.locked", stage(server, n))), false);
            }
        });
        return Project.phases().size();
    }

    /** С какой стадии предмет требования доступен (у тега — самый ранний). */
    static int stage(MinecraftServer server, Project.Need n) {
        return BuiltInRegistries.ITEM.stream().filter(i -> n.wants(new ItemStack(i))).mapToInt(i -> ItemStages.openFrom(server, i)).min().orElse(0);
    }
}
