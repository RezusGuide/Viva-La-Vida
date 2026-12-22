package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.village.Village;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Р5, схема Батыра 23.12 (заметка 29, пп. 4–9): к игроку житель переезжает, только когда игрок сам позовёт знакомого — кнопка «Живи у меня» в
 * окне жителя. Нужны «Бумага для соседа» (комната с печатью в доме игрока) со свободной кроватью и дружба не меньше {@code moveHearts} сердец.
 * Хозяин может попросить съехать — житель вернётся в свободный домик деревни. Нет места — никто не двигается. Один переезд на игрока за игровой
 * день, переезжают вечером ({@code moveEvening}), а не сразу; переезд записан в мире и переживает перезапуск. Староста не переезжает.
 */
public final class Moves {
    private Moves() {}

    /** Переезд вечером: дом и кровать (дом 0 — обратно в деревню), кто попросил, в какой день. */
    record Move(int home, @Nullable BlockPos bed, UUID by, long day) {}

    private static long day(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }

    /** Дома, где игрок живёт (со стенами). Их может быть несколько. */
    static List<HomeData.Home> homes(ServerPlayer p) {
        return PlayerHomes.homes(p.server).walled().stream().filter(h -> h.members().contains(p.getUUID())).toList();
    }

    /** Дом этого игрока, где живёт житель; null — живёт не у него. */
    @Nullable
    static HomeData.Home host(ServerPlayer p, String who) {
        int lodge = ResidentData.get(p.server).entry(who).lodge;
        if (lodge == 0) return null;
        for (HomeData.Home h : homes(p)) if (h.id() == lodge) return h;
        return null;
    }

    /** Свободная комната с печатью в этом доме, которую ещё никто не ждёт; null — нет. */
    @Nullable
    static BlockPos room(ServerLevel level, HomeData.Home home) {
        Map<String, Move> pending = ResidentData.get(level.getServer()).moves;
        for (Lodging.Room r : Lodging.rooms(level)) {
            if (!home.rooms().contains(r.bed())) continue;
            if (pending.values().stream().noneMatch(m -> r.bed().equals(m.bed))) return r.bed();
        }
        return null;
    }

    /** Свободная кровать деревни (домик): туда возвращается съехавший и приходит новичок. Обещанные съехавшим — заняты. */
    @Nullable
    static BlockPos village(ServerLevel level) {
        BlockPos point = Village.point(level.getServer());
        if (point == null) return null;
        ResidentData d = ResidentData.get(level.getServer());
        List<BlockPos> free = new ArrayList<>(Population.beds(level, point));
        for (ResidentData.Entry e : d.all.values()) free.remove(e.bed);
        free.removeIf(b -> dev.rezus.vivacore.village.Marks.taken(level.getServer(), b));
        long leaving = d.moves.values().stream().filter(m -> m.home == 0).count();
        return free.size() > leaving ? free.get((int) leaving) : null;
    }

    /**
     * Пункт старосты «Позови строителя: комната для соседа»: строитель назначен, у игрока есть дом с печатью, а свободной комнаты с «Бумагой для
     * соседа» нет. Без него за этой бумагой строителя не позвать: «Позови ко мне строителя» пропадает, как только у дома есть печать.
     */
    public static boolean neighbourOffered(ServerPlayer p) {
        if (dev.rezus.vivacore.VivaConfig.builderNicks().isEmpty() || dev.rezus.vivacore.builder.Builder.is(p)) return false;
        List<HomeData.Home> mine = homes(p);
        if (mine.isEmpty()) return false;
        for (HomeData.Home h : mine) if (room(p.serverLevel(), h) != null) return false;
        return true;
    }

    /** Староста посылает за строителем к дому игрока: заявка на «Бумагу для соседа». null — пункта нет. */
    @Nullable
    public static Component neighbour(ServerPlayer p) {
        if (!neighbourOffered(p)) return null;
        var kind = dev.rezus.vivacore.builder.Paper.Kind.MOVE_IN;
        if (dev.rezus.vivacore.builder.Requests.waiting(p.server, p.getUUID(), kind))
            return Component.translatable("vivacore.elder.builder.already", dev.rezus.vivacore.builder.Builder.name());
        HomeData.Home home = homes(p).getFirst();
        net.minecraft.core.GlobalPos at = home.pos();
        if (at == null || at.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            BlockPos bed = p.getRespawnPosition();
            at = net.minecraft.core.GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD, bed != null ? bed : p.blockPosition());
        }
        dev.rezus.vivacore.builder.Requests.moveIn(p.server, p, at);
        return Component.translatable("vivacore.elder.neighbour.called", dev.rezus.vivacore.builder.Builder.name());
    }

    /** Сколько свободных кроватей деревни (пустые домики): обещанные съехавшим — заняты. */
    public static int emptyBeds(ServerLevel level) {
        BlockPos point = Village.point(level.getServer());
        if (point == null) return 0;
        ResidentData d = ResidentData.get(level.getServer());
        List<BlockPos> free = new ArrayList<>(Population.beds(level, point));
        for (ResidentData.Entry e : d.all.values()) free.remove(e.bed);
        free.removeIf(b -> dev.rezus.vivacore.village.Marks.taken(level.getServer(), b));
        long leaving = d.moves.values().stream().filter(m -> m.home == 0).count();
        return (int) Math.max(0, free.size() - leaving);
    }

    /** Кнопки в окне жителя: у кого есть дом — «Живи у меня» или, если живёт у него, «Попросить съехать». */
    static void options(ServerPlayer p, Resident r, List<String> out) {
        if (r.who().equals("elder") || homes(p).isEmpty()) return;
        out.add(host(p, r.who()) != null ? "leave" : "live");
    }

    private static Component no(String why, Object... args) {
        return Component.translatable("vivacore.resident.move." + why, args);
    }

    /** «Живи у меня». */
    static Component live(ServerPlayer p, Resident r) {
        ResidentData d = ResidentData.get(p.server);
        String who = r.who();
        List<HomeData.Home> mine = homes(p);
        if (who.equals("elder") || mine.isEmpty()) return no("nohome");
        ResidentData.Entry e = d.entry(who);
        if (d.moves.containsKey(who)) return no("soon");
        if (host(p, who) != null) return no("already");
        if (e.lodge != 0) return no("taken"); // без повторов: живёт у других — сначала пусть они отпустят
        int need = ResidentConfig.get(ResidentConfig.MOVE_HEARTS);
        if (Friends.get(p.server).bond(p.getUUID(), who).hearts() < need) return no("hearts", need);
        HomeData.Home to = null; // из домов игрока — тот, где есть свободная комната с печатью
        BlockPos bed = null;
        for (HomeData.Home h : mine) if ((bed = room(p.serverLevel(), h)) != null) {
            to = h;
            break;
        }
        if (to == null) return no("room");
        if (today(p)) return no("today");
        d.moves.put(who, new Move(to.id(), bed, p.getUUID(), day(p.server)));
        d.movedOn.put(p.getUUID(), day(p.server));
        d.setDirty();
        return no("live");
    }

    /** «Попросить съехать»: только хозяин дома, где он живёт; в деревне должен быть свободный домик. */
    static Component leave(ServerPlayer p, Resident r) {
        ResidentData d = ResidentData.get(p.server);
        String who = r.who();
        if (host(p, who) == null) return no("notmine");
        if (d.moves.containsKey(who)) return no("soon");
        if (village(p.serverLevel()) == null) return no("nowhere");
        if (today(p)) return no("today");
        d.moves.put(who, new Move(0, null, p.getUUID(), day(p.server)));
        d.movedOn.put(p.getUUID(), day(p.server));
        d.setDirty();
        return no("leave");
    }

    /** Этот игрок сегодня уже кого-то переселял. */
    static boolean today(ServerPlayer p) {
        Long last = ResidentData.get(p.server).movedOn.get(p.getUUID());
        return last != null && last == day(p.server);
    }

    /** Раз в секунду: вечером (или если вечер уже прошёл — в первый же раз) переезды этого дня. Не вышло — переезд отменяется, игроку сказано. */
    static void tick(ServerLevel level) {
        ResidentData d = ResidentData.get(level.getServer());
        if (d.moves.isEmpty()) return;
        long day = day(level.getServer()), time = level.getDayTime() % 24000L;
        Iterator<Map.Entry<String, Move>> it = d.moves.entrySet().iterator();
        boolean done = false;
        while (it.hasNext()) {
            var x = it.next();
            Move m = x.getValue();
            if (day == m.day && time < ResidentConfig.get(ResidentConfig.MOVE_EVENING)) continue;
            if (m.bed != null && !level.isLoaded(m.bed)) continue; // дом игрока сейчас не загружен — ждём, а не отменяем
            it.remove();
            done = true;
            String who = x.getKey();
            boolean ok = m.home == 0 ? back(level, who) : in(level, who, m);
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(m.by);
            Component name = Component.translatable("vivacore.resident." + who + ".name");
            if (p != null) p.sendSystemMessage(Component.translatable("vivacore.resident.move." + (ok ? m.home == 0 ? "left" : "moved" : "failed"), name));
        }
        if (done) d.setDirty();
    }

    /** К игроку: комната всё ещё ждёт, житель ещё в деревне. */
    private static boolean in(ServerLevel level, String who, Move m) {
        ResidentData d = ResidentData.get(level.getServer());
        HomeData.Home h = HomeData.get(level.getServer()).byId(m.home);
        if (h == null || h.walls() == null || d.entry(who).lodge != 0 || m.bed == null) return false;
        if (Lodging.rooms(level).stream().noneMatch(r -> r.bed().equals(m.bed))) return false;
        return Population.lodge(level, who, h.walls(), m.bed).equals("done");
    }

    /** Обратно в деревню: свободный домик должен быть, иначе остаётся у игрока. Комната снова ждёт: бумага — на комнату, а не на жильца. */
    private static boolean back(ServerLevel level, String who) {
        ResidentData.Entry e = ResidentData.get(level.getServer()).entry(who);
        HomeData homes = HomeData.get(level.getServer());
        HomeData.Home was = homes.byId(e.lodge);
        BlockPos bed = e.bed;
        if (village(level) == null || !Population.unlodge(level, who)) return false;
        if (was != null && bed != null && !was.rooms().contains(bed)) {
            was.rooms().add(bed);
            homes.setDirty();
        }
        BlockPos point = Village.point(level.getServer());
        if (point != null) Population.settle(level, point);
        return true;
    }
}
