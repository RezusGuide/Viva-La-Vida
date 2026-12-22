package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.builder.MoveIn;
import dev.rezus.vivacore.builder.Paper;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.village.Marks;
import dev.rezus.vivacore.village.Village;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * «Бумага для соседа» (Р2): какая кровать свободна, дойдёт ли до неё житель, и что делать после печати. Место с печатью запоминает дом
 * ({@link HomeData.Home#rooms}). Есть житель без кровати — он въезжает сразу; нет — место ждёт приглашения (Р5: {@link #rooms} и
 * {@link Population#lodge(ServerLevel, String, PlayerHomes.Home, BlockPos)}).
 */
public final class Lodging implements MoveIn.Handler {
    private Lodging() {}

    static void register() {
        MoveIn.handler = new Lodging();
    }

    /** Свободная кровать с печатью и дом, где она стоит. */
    public record Room(PlayerHomes.Home home, BlockPos bed) {}

    /** Дом и кровать для проверки; home null — кровать в здании деревни; bed null — свободной нет. */
    private record Place(@Nullable PlayerHomes.Home home, @Nullable BlockPos bed) {}

    /** Где ждут соседа: печать стоит, кровать на месте и ничья. */
    public static List<Room> rooms(ServerLevel level) {
        List<Room> out = new ArrayList<>();
        for (HomeData.Home h : PlayerHomes.homes(level.getServer()).walled()) {
            for (BlockPos bed : h.rooms()) if (level.isLoaded(bed) && bed.equals(Population.head(level, bed)) && !taken(level, bed)) out.add(new Room(h.walls(), bed));
        }
        return out;
    }

    @Override
    public MoveIn.Walk walk(ServerLevel level, BlockPos at) {
        int far = ResidentConfig.get(ResidentConfig.HOME_DISTANCE);
        if (level.dimension() != Level.OVERWORLD || !Village.near(level.getServer(), GlobalPos.of(level.dimension(), at), far))
            return new MoveIn.Walk(false, Component.translatable("vivacore.resident.home.far", far), null);
        Place place = place(level, at);
        if (place == null) return new MoveIn.Walk(false, Component.translatable("vivacore.resident.home.open"), null);
        if (place.bed == null) return new MoveIn.Walk(false, Component.translatable("vivacore.builder.walk.no_bed"), null);
        String who = next(level);
        Routes.Trial t = Population.trial(level, who == null ? "" : who, place.home, place.bed);
        if (t.ok()) return new MoveIn.Walk(true, Component.translatable("vivacore.builder.walk.ok"), place.bed);
        BlockPos b = t.where();
        Component what = Component.translatable("vivacore.resident.trial.reason." + t.reason(), b == null ? "" : level.getBlockState(b).getBlock().getName());
        return new MoveIn.Walk(false, Component.translatable("vivacore.builder.walk.fail", what, b == null ? "?" : b.getX() + " " + b.getY() + " " + b.getZ()), b);
    }

    @Override
    public void accepted(ServerLevel level, BlockPos at, Paper paper) {
        Place place = place(level, at);
        if (place == null || place.home == null || place.bed == null) return; // кровать в деревне раздаст расселение
        HomeData data = PlayerHomes.homes(level.getServer());
        HomeData.Home home = place.home.home != null ? place.home.home : data.house(place.home);
        if (!home.rooms().contains(place.bed)) home.rooms().add(place.bed);
        data.touch();
        Population.routes.forget();
        String who = next(level);
        if (who == null || !Population.lodge(level, who, home.walls(), place.bed).equals("done")) return;
        Component line = Component.translatable("vivacore.resident.lodge.moved", Component.translatable("vivacore.resident." + who + ".name"));
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) p.sendSystemMessage(line);
    }

    /** Кому из жителей негде жить; null — у всех есть кровать. */
    @Nullable
    private static String next(ServerLevel level) {
        ResidentData data = ResidentData.get(level.getServer());
        List<? extends String> off = ResidentConfig.get(ResidentConfig.DISABLED);
        return Residents.ids().stream().filter(w -> !w.equals("elder") && !off.contains(w) && Newcomers.here(level.getServer(), w)).sorted().filter(w -> {
            ResidentData.Entry e = data.all.get(w);
            return e == null || e.bed == null && e.lodge == 0;
        }).findFirst().orElse(null);
    }

    @Nullable
    private static Place place(ServerLevel level, BlockPos at) {
        PlayerHomes.Home home = null;
        for (HomeData.Home h : PlayerHomes.homes(level.getServer()).walled()) if (Population.touches(h.walls(), at)) home = h.walls();
        if (home == null && !Marks.village(level.getServer(), at)) {
            home = PlayerHomes.find(level, at);
            if (home == null) return null;
            HomeData.Home same = HomeData.get(level.getServer()).overlapping(home); // дом уже записан, а строитель стоит у его двери
            if (same != null) home = same.walls();
        }
        PlayerHomes.Home in = home;
        List<BlockPos> beds = in != null
                ? in.cells.longStream().mapToObj(BlockPos::of).flatMap(c -> Arrays.stream(Direction.values()).map(c::relative)).map(p -> Population.head(level, p))
                        .filter(Objects::nonNull).distinct().toList()
                : BlockPos.betweenClosedStream(at.offset(-16, -8, -16), at.offset(16, 8, 16)).filter(level::isLoaded).filter(p -> p.equals(Population.head(level, p)))
                        .filter(p -> Marks.village(level.getServer(), p) && Population.isBed(level.getBlockState(p))).map(BlockPos::immutable).toList();
        return new Place(in, beds.stream().filter(b -> !taken(level, b)).min(Comparator.comparingDouble(b -> b.distSqr(at))).orElse(null));
    }

    /** Кровать чья-то: жителя, хозяина дома (на ней печать «дом») или игрока, который сейчас в сети. */
    private static boolean taken(ServerLevel level, BlockPos bed) {
        for (ResidentData.Entry e : ResidentData.get(level.getServer()).all.values()) if (bed.equals(e.bed)) return true;
        for (HomeData.Home h : HomeData.get(level.getServer()).homes()) if (h.pos() != null && h.pos().dimension() == level.dimension() && bed.equals(h.pos().pos())) return true;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) if (bed.equals(p.getRespawnPosition()) && p.getRespawnDimension() == level.dimension()) return true;
        return false;
    }
}
