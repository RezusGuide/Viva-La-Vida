package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.compat.HostileSkiesCompat;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.phys.Vec3;

/**
 * «Мародёры» (задача 22, продолжение, п. B). По земле — настоящий ванильный рейд у дома, как в
 * {@link RaidEvent} (Create: Pillagers Arise добавляет только постройки, своих мобов в нём нет), с воздуха — корабли
 * Hostile Skies, набор по стадии сервера. Разбойники рейда вскрывают сундуки, бочки и шалкеры вне щитов
 * ({@link MarauderLootGoal}); убитый роняет награбленное. Корабли прилетают, когда кто-то из игроков рядом с домом: без
 * игроков Hostile Skies сразу уводит их обратно. Победа — отбитый рейд на земле; корабли к ней не привязаны.
 * Номера в «09 Тесты» нет — MarauderGameTests.
 */
public final class MarauderEvent extends RaidEvent {
    static final String SHIPS = "ships", SENT = "sent", NEXT = "next", STOLEN = "stolen";
    /** Рядом с домом — столько блоков. */
    private static final double NEAR = 96;
    /** Между кораблями, тики. */
    private static final int SHIP_GAP = 200;

    static EventManager.Started start(MinecraftServer server, String playerName, GlobalPos target, int level, int ticks) {
        EventManager.Started started = startRaid(server, EventKind.MARAUDERS, playerName, target, level, ticks);
        HostileSkiesCompat.preload(server, fleet(ServerStage.get(server))); // корабли прилетят позже — шаблоны успеют прочитаться
        return started;
    }

    /** Корабли стадии: строка самой высокой стадии ≤ stage, повторяется до shipCount. */
    static List<String> fleet(int stage) {
        List<String> ships = List.of();
        int best = 0;
        for (String line : VivaConfig.marauderShips()) {
            int eq = line.indexOf('=');
            int s = eq > 0 ? Mth.getInt(line.substring(0, eq).trim(), 0) : 0;
            if (s < 1 || s > stage || s < best) continue;
            best = s;
            ships = List.of(line.substring(eq + 1).trim().split("\\|"));
        }
        List<String> out = new ArrayList<>();
        for (int i = 0; i < VivaConfig.marauderShipCount() && !ships.isEmpty(); i++) out.add(ships.get(i % ships.size()).trim());
        return out;
    }

    @Override
    void tick(MinecraftServer server, ActiveEvent e) {
        super.tick(server, e);
        ServerLevel level = level(server, e);
        Raid raid = raid(server, e);
        if (level == null || raid == null || raid.isStopped() || server.getTickCount() % 20 != 0) return;
        for (Raider r : raid.getAllRaiders()) MarauderLootGoal.give(r, e.id());
        int sent = e.data().getInt(SENT);
        List<String> fleet = fleet(ServerStage.get(server));
        if (sent >= fleet.size() || !HostileSkiesCompat.loaded() || level.getGameTime() < e.data().getLong(NEXT)) return;
        Vec3 home = Vec3.atCenterOf(center(e));
        if (level.players().stream().noneMatch(p -> !p.isSpectator() && !dev.rezus.vivacore.builder.Builder.is(p) && p.position().distanceToSqr(home) < NEAR * NEAR)) return;
        sendShip(level, e, fleet.get(sent), sent, fleet.size());
    }

    /** Корабль номер i: каждый со своей стороны и кружит вокруг своей точки — чтобы не столкнулись. */
    @Nullable
    static UUID sendShip(ServerLevel level, ActiveEvent e, String ship, int i, int of) {
        double a = Mth.TWO_PI * i / Math.max(1, of) + e.id();
        Vec3 from = new Vec3(Math.cos(a), 0, Math.sin(a));
        UUID id = HostileSkiesCompat.spawn(level, Vec3.atCenterOf(center(e)).add(from.scale(40)), from, ship);
        e.data().putInt(SENT, i + 1);
        e.data().putLong(NEXT, level.getGameTime() + SHIP_GAP);
        if (id != null) {
            ListTag list = e.data().getList(SHIPS, Tag.TAG_STRING);
            list.add(StringTag.valueOf(id.toString()));
            e.data().put(SHIPS, list);
            for (ServerPlayer p : level.players()) {
                if (p.blockPosition().distSqr(center(e)) > 4 * NEAR * NEAR) continue;
                p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 64f, 0.8f);
                p.displayClientMessage(Component.translatable("vivacore.event.marauders.ship", i + 1, of), true);
            }
            VivaCore.LOGGER.info("Viva Core: мародёры — корабль {} ({} из {})", ship, i + 1, of);
        }
        EventData.get(level.getServer()).setDirty();
        return id;
    }

    static List<UUID> ships(ActiveEvent e) {
        List<UUID> out = new ArrayList<>();
        for (Tag t : e.data().getList(SHIPS, Tag.TAG_STRING)) out.add(UUID.fromString(t.getAsString()));
        return out;
    }

    /** Разбойник ивента №id унёс n предметов. */
    static void stolen(MinecraftServer server, int id, int n) {
        ActiveEvent e = EventData.get(server).byId(id);
        if (e == null) return;
        CompoundTag d = e.data();
        d.putInt(STOLEN, d.getInt(STOLEN) + n);
        EventData.get(server).setDirty();
    }

    @Override
    void onEnd(MinecraftServer server, ActiveEvent e, End reason) {
        super.onEnd(server, e, reason);
        // отбились — корабли остаются добычей; оператор остановил — исчезают сразу; иначе их уводит сам мод,
        // дождавшись, пока игроки сойдут с борта
        if (reason == End.WON) return;
        for (UUID ship : ships(e)) {
            if (reason == End.STOPPED) HostileSkiesCompat.remove(ship);
            else HostileSkiesCompat.depart(ship);
        }
    }

    @Override
    public Component title(ActiveEvent e) {
        return Component.translatable("vivacore.event.marauders", e.data().getString(PLAYER));
    }

    @Override
    Component startMessage(ActiveEvent e) {
        BlockPos c = center(e);
        return Component.translatable(HostileSkiesCompat.loaded() ? "vivacore.event.marauders.start" : "vivacore.event.marauders.start.ground",
                e.data().getString(PLAYER), c.getX(), c.getZ());
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        if (reason == End.WON) return Component.translatable("vivacore.event.marauders.end.won", e.data().getString(PLAYER));
        int n = e.data().getInt(STOLEN);
        return n > 0 ? Component.translatable("vivacore.event.marauders.end.looted", e.data().getString(PLAYER), n)
                : Component.translatable("vivacore.event.marauders.end.left", e.data().getString(PLAYER));
    }
}
