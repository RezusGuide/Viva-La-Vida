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
 * Новые жители (Р5, схема Батыра 23.12). Файл с {@code "invited": true} — житель не местный: в деревне его нет, пока не пришёл. Есть свободный
 * домик (кровать деревни) и {@link Growth#free} — на восходе приходит случайный из тех, кого ещё нет, один за утро ({@code newcomersPerMorning}):
 * въезжает в домик, деревне очки ({@link Growth#arrived}), староста рассказывает всем, кто пришёл, новичок говорит первые слова. К игроку новичок
 * не въезжает: игрок зовёт к себе знакомого сам ({@link Moves}). У старосты — «Кого вы ждёте?».
 */
public final class Newcomers {
    private Newcomers() {}

    /** Кто ещё может прийти: позваны по файлу, ещё не пришли, не выключены. */
    static List<String> candidates(MinecraftServer server) {
        ResidentData d = ResidentData.get(server);
        List<? extends String> off = ResidentConfig.get(ResidentConfig.DISABLED);
        return Residents.ids().stream().filter(w -> !w.equals(Smith.ID) && Residents.file(w).invited() && !d.came.contains(w) && !off.contains(w) && ready(server, w)).sorted().toList();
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

    /** Пришёл хотя бы один новый житель. */
    public static boolean any(MinecraftServer server) {
        return !ResidentData.get(server).came.isEmpty();
    }

    /** Житель в деревне: местный — всегда, новый — когда пришёл. */
    public static boolean here(MinecraftServer server, String who) {
        if (who.equals(Smith.ID)) return Smith.joined(server); // пришёл не по утру, а после разговора
        return !Residents.file(who).invited() || ResidentData.get(server).came.contains(who);
    }

    /** У старосты вместо «Позвать соседа» — «Кого вы ждёте?»: кого и чего. */
    public static void options(ServerPlayer p, List<String> out) {
        if (!ResidentConfig.get(ResidentConfig.ENABLED) || Village.point(p.server) == null) return;
        out.add("newcomers");
    }

    /** «Кого вы ждёте?»: всех ждали — пришли; деревне тесно; негде жить — домик; всё есть — на рассвете кто-нибудь придёт. */
    public static Component news(ServerPlayer p) {
        if (candidates(p.server).isEmpty()) return Component.translatable("vivacore.resident.invite.nobody");
        if (Growth.free(p.server) <= 0) return Component.translatable("vivacore.resident.invite.level", Growth.limit(p.server));
        if (room(p.server.overworld()) == null) return Component.translatable("vivacore.resident.invite.house");
        return Component.translatable("vivacore.resident.invite.soon");
    }

    /** Где будет жить новичок: свободная кровать деревни (домик). В дом игрока новичок не въезжает никогда — туда зовут знакомых. */
    @Nullable
    static BlockPos room(ServerLevel level) {
        return Moves.village(level);
    }

    private static long day(ServerLevel level) {
        return level.getDayTime() / 24000L;
    }

    /**
     * Раз в секунду, пока деревня загружена. Утро смотрим один раз в день — в первый раз, когда деревня загружена: на восходе или, если тогда
     * у деревни никого не было, при первом приходе игрока (новичок «пришёл на рассвете» и уже дома, не больше одного; пропуски не копятся).
     * Свободной кровати не видно, а домик не загружен, — утро не тратим: посмотрим, когда загрузится.
     */
    static void tick(ServerLevel level) {
        ResidentData d = ResidentData.get(level.getServer());
        long day = day(level);
        if (d.morning == day) return;
        boolean dawn = level.getDayTime() % 24000L < ResidentConfig.get(ResidentConfig.NEWCOMER_SUNRISE);
        int n = dawn ? ResidentConfig.get(ResidentConfig.NEWCOMERS_MORNING) : Math.min(1, ResidentConfig.get(ResidentConfig.NEWCOMERS_MORNING));
        for (int i = 0; i < n; i++) {
            List<String> can = candidates(level.getServer());
            if (can.isEmpty() || Growth.free(level.getServer()) <= 0) break;
            if (room(level) == null) {
                if (i == 0 && dev.rezus.vivacore.village.Builds.cottageUnloaded(level)) return; // утро не тратим
                break;
            }
            come(level, pick(can, level.getRandom()), !dawn);
        }
        d.morning = day;
        d.setDirty();
    }

    /** Пришёл: место в деревне, очки, слова старосты всем и первые слова новичка. */
    static void come(ServerLevel level, String who, boolean missed) {
        MinecraftServer server = level.getServer();
        ResidentData d = ResidentData.get(server);
        d.came.add(who);
        d.setDirty();
        Growth.arrived(server, who);
        BlockPos point = Village.point(server);
        if (point != null) Population.settle(level, point);
        Component name = Component.translatable("vivacore.resident." + who + ".name");
        Component elder = Component.translatable(missed ? "vivacore.resident.invite.dawn" : "vivacore.resident.invite.came", name, Component.translatable(voice(who, "elder")));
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
