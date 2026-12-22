package dev.rezus.vivacore.builder;

import dev.rezus.vivacore.VivaConfig;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Заявки: игрок просит старосту, у строителя — список «кто, что, где», щелчок переносит на место. */
public final class Requests {
    private Requests() {}

    /** Можно ли позвать строителя: он назначен, а у дома игрока ещё нет печати. */
    public static boolean offered(ServerPlayer p) {
        if (VivaConfig.builderNicks().isEmpty() || Builder.is(p)) return false;
        PapersData.Entry e = PapersData.get(p.server).home(p.getUUID());
        dev.rezus.vivacore.home.HomeData homes = dev.rezus.vivacore.home.HomeData.get(p.server);
        // отметил другой дом — переехал, нужна новая бумага
        return e == null || !e.paper().stamped() || homes.homeOf(p.getUUID()).isEmpty() || homes.marked(p.getUUID()) != null;
    }

    /** Просьба старосте «позови строителя к моему дому». Место — кровать игрока. @return ответ старосты */
    public static Component home(ServerPlayer p) {
        PapersData d = PapersData.get(p.server);
        for (PapersData.Request r : d.requests) {
            if (r.kind() == Paper.Kind.HOME && r.by().equals(p.getUUID())) return Component.translatable("vivacore.elder.builder.already", Builder.name());
        }
        if (p.getRespawnPosition() == null) return Component.translatable("vivacore.elder.builder.no_bed");
        add(p.server, Paper.Kind.HOME, "", p.getUUID(), p.getGameProfile().getName(), Component.translatable("vivacore.paper.home"),
                GlobalPos.of(p.getRespawnDimension(), p.getRespawnPosition()));
        return Component.translatable("vivacore.builder.called", Builder.name());
    }

    /** Стройка деревни готова (зовёт движок строек, Р1). Повторная заявка на ту же стройку ничего не меняет. */
    public static void work(MinecraftServer server, ServerPlayer by, String id, Component title, GlobalPos pos) {
        for (PapersData.Request r : PapersData.get(server).requests) if (r.kind() == Paper.Kind.BUILDING && r.target().equals(id)) return;
        add(server, Paper.Kind.BUILDING, id, by.getUUID(), by.getGameProfile().getName(), title, pos);
    }

    /** Есть ли у строителя заявка этого вида от этого игрока (агент деревни, Р5: «уже послал»). */
    public static boolean waiting(MinecraftServer server, UUID by, Paper.Kind kind) {
        for (PapersData.Request r : PapersData.get(server).requests) if (r.kind() == kind && r.by().equals(by)) return true;
        return false;
    }

    /** Есть ли у строителя заявка на эту стройку деревни (агент деревни: «Готово! Зови строителя» снова — только когда заявки нет). */
    public static boolean workWaiting(MinecraftServer server, String id) {
        for (PapersData.Request r : PapersData.get(server).requests) if (r.kind() == Paper.Kind.BUILDING && r.target().equals(id)) return true;
        return false;
    }

    /** Дом для соседа готов (Р5). */
    public static void moveIn(MinecraftServer server, ServerPlayer by, GlobalPos pos) {
        for (PapersData.Request r : PapersData.get(server).requests) if (r.kind() == Paper.Kind.MOVE_IN && r.pos().equals(pos)) return;
        add(server, Paper.Kind.MOVE_IN, "", by.getUUID(), by.getGameProfile().getName(), Component.translatable("vivacore.paper.move_in"), pos);
    }

    private static void add(MinecraftServer server, Paper.Kind kind, String target, UUID by, String name, Component title, GlobalPos pos) {
        PapersData d = PapersData.get(server);
        d.requests.add(new PapersData.Request(d.nextId++, kind, target, by, name, title, pos, System.currentTimeMillis()));
        d.setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (Builder.is(p)) p.sendSystemMessage(Component.translatable("vivacore.builder.requests.new", name, title));
        }
    }

    /** Ближайшая заявка вокруг строителя. */
    @Nullable
    static PapersData.Request near(ServerPlayer p) {
        PapersData.Request best = null;
        double max = Math.pow(VivaConfig.builderRequestRadius(), 2);
        for (PapersData.Request r : PapersData.get(p.server).requests) {
            if (r.pos().dimension() != p.level().dimension()) continue;
            double d = r.pos().pos().distSqr(p.blockPosition());
            if (d <= max) {
                max = d;
                best = r;
            }
        }
        return best;
    }

    /** Показать строителю список. */
    public static void open(ServerPlayer p) {
        if (!Builder.is(p)) {
            p.displayClientMessage(Component.translatable("vivacore.builder.error.not_builder"), true);
            return;
        }
        long now = System.currentTimeMillis();
        BuilderNetwork.send(p, new BuilderNetwork.RequestList(PapersData.get(p.server).requests.stream().map(r -> new BuilderNetwork.RequestRow(r.id(), r.kind(),
                r.name(), r.title(), r.pos().pos(), r.pos().dimension().location(), (int) Math.max(0, (now - r.time()) / 60_000))).toList(),
                HomeTrial.open(p.server) ? HomeTrial.homeless(p.server) : List.of()));
    }

    /** Щелчок по заявке: строитель на месте. @return почему нельзя; null — готово */
    @Nullable
    static Component go(ServerPlayer p, int id) {
        if (!Builder.is(p)) return Component.translatable("vivacore.builder.error.not_builder");
        PapersData.Request r = PapersData.get(p.server).request(id);
        ServerLevel level = r == null ? null : p.server.getLevel(r.pos().dimension());
        if (level == null) return Component.translatable("vivacore.builder.error.no_request");
        Vec3 to = spot(level, r.pos().pos());
        p.stopRiding();
        p.teleportTo(level, to.x, to.y, to.z, p.getYRot(), p.getXRot());
        return null;
    }

    /** Свободное место рядом: сначала у самой точки, потом на поверхности над ней. */
    static Vec3 spot(ServerLevel level, BlockPos at) {
        level.getChunk(at);
        for (int r = 0; r <= 3; r++) {
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-r, -1, -r), at.offset(r, 2, r))) {
                if (level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP) && free(level, p) && free(level, p.above())) {
                    return Vec3.atBottomCenterOf(p);
                }
            }
        }
        return Vec3.atBottomCenterOf(level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at));
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty();
    }
}
