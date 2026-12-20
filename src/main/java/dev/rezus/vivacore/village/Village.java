package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.companion.CatReactions;
import dev.rezus.vivacore.compat.BoryaBridge;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Деревня фелинов (задача 24, пп. 1–2; заметка «21 Деревня фелинов»). Строит её Батыр; здесь — точка, возрождение
 * игроков без своей кровати, защита коробкой и дорога от капсулы: кот ведёт, в Летописи — метка. Точка возрождения
 * игроку не записывается (её читают набеги как «дом»), место меняется только в момент возрождения.
 * <p>
 * Периодически — раз в секунду и только для тех, кто в деревне ещё не был. Номеров в «09 Тесты» нет — {@code VillageGameTests}.
 */
public final class Village {
    private Village() {}

    /** Кто ещё не дошёл: игрок → повёл ли его кот в этом заходе. */
    private static final Map<UUID, Boolean> ON_THE_WAY = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(Village::onLogin);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> ON_THE_WAY.remove(e.getEntity().getUUID()));
        bus.addListener(Village::onRespawn);
        bus.addListener(Village::onServerTick);
        bus.addListener((ServerStoppedEvent e) -> ON_THE_WAY.clear());
        Elder.register(bus);
    }

    // ---------------------------------------------------------------- точка и защита

    static void setPoint(MinecraftServer server, BlockPos pos, float yaw) {
        VillageData d = VillageData.get(server);
        d.point = pos.immutable();
        d.yaw = yaw;
        d.setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) await(p);
    }

    /** Точка деревни для Летописи; null — не задана. */
    @Nullable
    public static BlockPos point(MinecraftServer server) {
        return VillageData.get(server).point;
    }

    /** Деревня под защитой, как постройка ({@code SiteProtection}): коробка ровно по двум углам, без отступа. */
    public static boolean protects(MinecraftServer server, BlockPos pos) {
        if (!VivaConfig.villageProtect()) return false;
        BoundingBox b = VillageData.get(server).box;
        return b != null && b.isInside(pos);
    }

    /** Место в деревне или ближе margin блоков к ней (по горизонтали): сюда рейды и ракеты не целятся, защита включена или нет. */
    public static boolean near(MinecraftServer server, GlobalPos at, int margin) {
        if (at.dimension() != Level.OVERWORLD) return false;
        VillageData d = VillageData.get(server);
        int x = at.pos().getX(), z = at.pos().getZ();
        if (d.box != null && x >= d.box.minX() - margin && x <= d.box.maxX() + margin && z >= d.box.minZ() - margin && z <= d.box.maxZ() + margin) return true;
        return d.point != null && Math.hypot(x - d.point.getX(), z - d.point.getZ()) <= VivaConfig.villageRadius() + margin;
    }

    // ---------------------------------------------------------------- возрождение

    private static void onRespawn(PlayerRespawnPositionEvent e) {
        DimensionTransition to = respawn((ServerPlayer) e.getEntity(), e.getDimensionTransition());
        if (to != null) e.setDimensionTransition(to);
    }

    /** Куда вместо общего спавна; null — у игрока есть своя точка, деревни нет или это выключено. */
    @Nullable
    static DimensionTransition respawn(ServerPlayer p, DimensionTransition was) {
        VillageData d = VillageData.get(p.server);
        boolean own = p.getRespawnPosition() != null && !was.missingRespawnBlock();
        if (own || d.point == null || !VivaConfig.villageRespawn()) return null;
        return new DimensionTransition(p.server.overworld(), free(p.server.overworld(), d.point), Vec3.ZERO, d.yaw, 0, was.missingRespawnBlock(),
                was.postDimensionTransition());
    }

    /** Точка занята блоками — выше, до первого свободного места. */
    static Vec3 free(ServerLevel level, BlockPos at) {
        BlockPos p = at;
        for (int i = 0; i < 16; i++, p = p.above()) {
            if (level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) break;
        }
        return Vec3.atBottomCenterOf(p);
    }

    // ---------------------------------------------------------------- дорога

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)) await(p);
    }

    private static void await(ServerPlayer p) {
        VillageData d = VillageData.get(p.server);
        if (d.point == null || d.arrived.contains(p.getUUID())) return;
        if (ON_THE_WAY.putIfAbsent(p.getUUID(), false) == null) {
            p.sendSystemMessage(Component.translatable("vivacore.village.mark"));
        }
    }

    private static void onServerTick(ServerTickEvent.Post e) {
        Magic.casting(false);
        if (ON_THE_WAY.isEmpty() || e.getServer().getTickCount() % 20 != 0) return;
        for (UUID id : ON_THE_WAY.keySet().toArray(UUID[]::new)) {
            ServerPlayer p = e.getServer().getPlayerList().getPlayer(id);
            if (p == null || !walk(p, ON_THE_WAY.get(id))) ON_THE_WAY.remove(id);
        }
    }

    /** @return false — дошёл, больше не проверять */
    static boolean walk(ServerPlayer p, boolean led) {
        VillageData d = VillageData.get(p.server);
        if (d.point == null) return false;
        if (p.level().dimension() != Level.OVERWORLD || p.isSpectator() || !p.isAlive()) return true;
        if (away(p, d.point) <= VivaConfig.villageRadius()) {
            arrive(p);
            return false;
        }
        // кота заводят не сразу: спросим ещё через секунду
        if (!led && guide(p, d.point)) ON_THE_WAY.put(p.getUUID(), true);
        return true;
    }

    private static double away(ServerPlayer p, BlockPos to) {
        return Math.hypot(p.getX() - to.getX() - 0.5, p.getZ() - to.getZ() - 0.5);
    }

    static void arrive(ServerPlayer p) {
        VillageData d = VillageData.get(p.server);
        if (!d.arrived.add(p.getUUID())) return;
        d.setDirty();
        p.sendSystemMessage(Component.translatable("vivacore.village.arrived"));
        CatReactions.village(p, "arrive");
    }

    /** Как будто в деревне ещё не был (команда оператора). */
    static void forget(ServerPlayer p) {
        VillageData d = VillageData.get(p.server);
        d.arrived.remove(p.getUUID());
        d.met.remove(p.getUUID());
        ON_THE_WAY.remove(p.getUUID());
        await(p);
    }

    /** Свой кот идёт впереди. false — кота рядом нет (или старый мод кота). */
    static boolean guide(ServerPlayer p, BlockPos to) {
        if (VivaConfig.villageLeadMinutes() == 0) return true;
        if (!BoryaBridge.lead(p, to, VivaConfig.villageRadius(), VivaConfig.villageLeadMinutes() * 60)) return false;
        CatReactions.village(p, "lead");
        return true;
    }

    /** /viva village: где деревня, и кот ведёт туда снова. */
    static int ask(ServerPlayer p) {
        BlockPos to = point(p.server);
        if (to == null) {
            p.sendSystemMessage(Component.translatable("vivacore.village.unknown"));
            return 0;
        }
        p.sendSystemMessage(Component.translatable("vivacore.village.where", to.getX(), to.getY(), to.getZ()));
        if (p.level().dimension() == Level.OVERWORLD && away(p, to) > VivaConfig.villageRadius()) guide(p, to);
        return 1;
    }
}
