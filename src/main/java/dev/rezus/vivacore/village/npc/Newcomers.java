package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.village.Growth;
import dev.rezus.vivacore.village.Village;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Новые жители (Р5). Файл с {@code "invited": true} — житель не местный: в деревне его нет, пока не позвали. Есть место (кровать с «Бумагой для
 * соседа» в доме игрока или свободная кровать деревни) и {@link Growth#free} — у старосты «Позвать соседа». Позвали — наутро приходит случайный из тех,
 * кого ещё нет: въезжает, деревне очки ({@link Growth#arrived}), староста рассказывает всем, кто пришёл, а новичок говорит первые слова.
 */
public final class Newcomers {
    private Newcomers() {}

    /** Кто ещё может прийти: позваны по файлу, ещё не пришли, не выключены. */
    static List<String> candidates(MinecraftServer server) {
        ResidentData d = ResidentData.get(server);
        List<? extends String> off = ResidentConfig.get(ResidentConfig.DISABLED);
        return Residents.ids().stream().filter(w -> Residents.file(w).invited() && !d.came.contains(w) && !off.contains(w) && ready(server, w)).sorted().toList();
    }

    /** Условие прихода из файла: {@code nether} — кто-то из игроков уже был в Незере (запомнено или видно по достижению у тех, кто в сети). */
    static boolean ready(MinecraftServer server, String who) {
        String after = Residents.file(who).after();
        if (after.isEmpty()) return true;
        if (!after.equals("nether")) return false; // неизвестное условие — не приходит, пока не научим
        ResidentData d = ResidentData.get(server);
        if (d.nether) return true;
        var adv = server.getAdvancements().get(net.minecraft.resources.ResourceLocation.withDefaultNamespace("story/enter_the_nether"));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.level().dimension() == net.minecraft.world.level.Level.NETHER || adv != null && p.getAdvancements().getOrStartProgress(adv).isDone()) {
                d.nether = true;
                d.setDirty();
                return true;
            }
        }
        return false;
    }

    /** Жребий: редкие — вчетверо реже. */
    static String pick(List<String> can, net.minecraft.util.RandomSource rnd) {
        int sum = 0;
        for (String w : can) sum += Residents.file(w).rare() ? 1 : 4;
        int roll = rnd.nextInt(sum);
        for (String w : can) if ((roll -= Residents.file(w).rare() ? 1 : 4) < 0) return w;
        return can.getLast();
    }

    /** Житель в деревне: местный — всегда, новый — когда пришёл. */
    static boolean here(MinecraftServer server, String who) {
        return !Residents.file(who).invited() || ResidentData.get(server).came.contains(who);
    }

    /** Кнопка у старосты: есть кого позвать, и никого ещё не ждут. */
    public static void options(ServerPlayer p, List<String> out) {
        if (!ResidentConfig.get(ResidentConfig.ENABLED) || Village.point(p.server) == null) return;
        if (ResidentData.get(p.server).invitedDay < 0 && !candidates(p.server).isEmpty()) out.add("invite");
    }

    /** «Позвать соседа»: позвал — наутро придёт; нет места — чего не хватает: уровня деревни или дома. */
    public static Component invite(ServerPlayer p) {
        ResidentData d = ResidentData.get(p.server);
        if (d.invitedDay >= 0) return Component.translatable("vivacore.resident.invite.waiting");
        if (candidates(p.server).isEmpty()) return Component.translatable("vivacore.resident.invite.nobody");
        if (Growth.free(p.server) <= 0) return Component.translatable("vivacore.resident.invite.level", Growth.limit(p.server));
        if (room(p.server.overworld()) == null) return Component.translatable("vivacore.resident.invite.house");
        d.invitedDay = day(p.server.overworld());
        d.setDirty();
        return Component.translatable("vivacore.resident.invite.done");
    }

    /** Где будет жить новичок: свободная кровать с печатью у игрока или свободная кровать деревни; null — негде. */
    @Nullable
    static Object room(ServerLevel level) {
        List<Lodging.Room> rooms = Lodging.rooms(level);
        if (!rooms.isEmpty()) return rooms.getFirst();
        BlockPos point = Village.point(level.getServer());
        return point == null ? null : spare(level, point);
    }

    /** Свободная кровать деревни: ничья и не в чужом доме. */
    @Nullable
    private static BlockPos spare(ServerLevel level, BlockPos point) {
        ResidentData d = ResidentData.get(level.getServer());
        List<BlockPos> free = new ArrayList<>(Population.beds(level, point));
        for (ResidentData.Entry e : d.all.values()) free.remove(e.bed);
        return free.stream().filter(b -> !dev.rezus.vivacore.village.Marks.taken(level.getServer(), b)).findFirst().orElse(null);
    }

    private static long day(ServerLevel level) {
        return level.getDayTime() / 24000L;
    }

    /** Раз в секунду: позвали вчера (или раньше), сейчас утро — пришёл. Места не стало — ждём, пока появится. */
    static void tick(ServerLevel level) {
        ResidentData d = ResidentData.get(level.getServer());
        if (d.invitedDay < 0 || day(level) <= d.invitedDay || level.getDayTime() % 24000L >= 6000L) return;
        List<String> can = candidates(level.getServer());
        if (can.isEmpty()) { // все уже пришли (файлы сменили) — приглашение снимается
            d.invitedDay = -1;
            d.setDirty();
            return;
        }
        if (Growth.free(level.getServer()) <= 0 || room(level) == null) return;
        come(level, pick(can, level.getRandom()));
    }

    /** Пришёл: место в деревне, очки, слова старосты всем и первые слова новичка. */
    static void come(ServerLevel level, String who) {
        MinecraftServer server = level.getServer();
        ResidentData d = ResidentData.get(server);
        d.came.add(who);
        d.invitedDay = -1;
        d.setDirty();
        Growth.arrived(server, who);
        if (room(level) instanceof Lodging.Room r) Population.lodge(level, who, r.home(), r.bed());
        BlockPos point = Village.point(server);
        if (point != null) Population.settle(level, point);
        Component name = Component.translatable("vivacore.resident." + who + ".name");
        Component elder = Component.translatable("vivacore.resident.invite.came", name, Component.translatable(voice(who, "elder")));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(elder);
        Resident r = Population.find(level, who);
        if (r != null) r.say(voice(who, "arrive"));
        dev.rezus.vivacore.VivaCore.LOGGER.info("Viva Core: в деревню пришёл новый житель {}", who);
    }

    /** Слова о приходе: свои у жителя с именем ({@code race.sedge.arrive}), иначе — его народа ({@code race.fox.arrive}). */
    static String voice(String who, String what) {
        String own = "vivacore.race." + who + "." + what;
        return Talks.known(own) ? own : "vivacore.race." + Residents.file(who).race() + "." + what;
    }
}
