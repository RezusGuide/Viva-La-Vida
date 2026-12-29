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
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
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
    /** Разговор кота после пробуждения: игрок → {следующая строка, сколько секунд ждать}. */
    private static final Map<UUID, int[]> INTRO = new HashMap<>();
    /** Строки {@code vivacore.companion.intro.1..N}: испуг, привет, страшная ночь, «пойдём к старосте». */
    static final int INTRO_LINES = 5;

    public static void register(IEventBus bus) {
        bus.addListener(Village::onLogin);
        bus.addListener(NewYear::onJoin);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            ON_THE_WAY.remove(e.getEntity().getUUID());
            INTRO.remove(e.getEntity().getUUID()); // недослушал — при следующем входе с начала
        });
        bus.addListener(Village::onRespawn);
        bus.addListener(Village::onServerTick);
        bus.addListener((ServerStoppedEvent e) -> {
            ON_THE_WAY.clear();
            INTRO.clear();
        });
        Elder.register(bus);
        Reputation.register(bus);
        Growth.register(bus);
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

    /** Деревня под защитой, как постройка ({@code SiteProtection}): коробка ровно по двум углам и участки с полосой (Р6), без домов игроков. */
    public static boolean protects(MinecraftServer server, BlockPos pos) {
        if (!VivaConfig.villageProtect()) return false;
        VillageData d = VillageData.get(server);
        if (d.box != null && d.box.isInside(pos)) return true;
        boolean in = false;
        for (Land l : d.lands) {
            if (l.players && l.has(pos.getX(), pos.getY(), pos.getZ(), 0)) return false; // дом игрока стоит и у самой таверны — защищает его хозяин
            in |= l.joined && !l.players && l.has(pos.getX(), pos.getY(), pos.getZ(), Growth.strip());
        }
        return in;
    }

    /** Место в деревне или ближе margin блоков к ней (по горизонтали), защита включена или нет. */
    public static boolean near(MinecraftServer server, GlobalPos at, int margin) {
        return near(server, at, margin, true);
    }

    /** @param homes считать ли деревней дома игроков: для рейдов, ракет и молний — нет, иначе дом в границе неуязвим (Р6) */
    public static boolean near(MinecraftServer server, GlobalPos at, int margin, boolean homes) {
        if (at.dimension() != Level.OVERWORLD) return false;
        VillageData d = VillageData.get(server);
        int x = at.pos().getX(), z = at.pos().getZ();
        if (Growth.core(d, x, z, margin)) return true;
        for (Land l : d.lands) if (l.joined && (homes || !l.players) && l.over(x, z, margin + Growth.strip())) return true;
        return false;
    }

    /** До самого дальнего края деревни от её точки, но не меньше base: где искать кровати, дорожки и врагов. */
    public static int extent(MinecraftServer server, int base) {
        VillageData d = VillageData.get(server);
        int r = base;
        if (d.point != null) for (Land l : d.lands) {
            if (!l.joined || l.box == null) continue;
            r = Math.max(r, Growth.strip() + Math.max(Math.max(d.point.getX() - l.box.minX(), l.box.maxX() - d.point.getX()),
                    Math.max(d.point.getZ() - l.box.minZ(), l.box.maxZ() - d.point.getZ())));
        }
        return r;
    }

    // ---------------------------------------------------------------- возрождение

    private static void onRespawn(PlayerRespawnPositionEvent e) {
        DimensionTransition to = respawn((ServerPlayer) e.getEntity(), e.getDimensionTransition());
        if (to != null) e.setDimensionTransition(to);
    }

    /** Куда вместо общего спавна; null — у игрока есть своя точка, деревни нет или это выключено. */
    @Nullable
    public static DimensionTransition respawn(ServerPlayer p, DimensionTransition was) {
        VillageData d = VillageData.get(p.server);
        boolean own = p.getRespawnPosition() != null && !was.missingRespawnBlock();
        if (own || d.point == null || !VivaConfig.villageRespawn() || !Reputation.respawnsInVillage(p)) return null; // «Чужак» — у капсулы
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

    /** Игрок уже говорил со старостой. */
    public static boolean met(ServerPlayer p) {
        return VillageData.get(p.server).met.contains(p.getUUID());
    }

    // ---------------------------------------------------------------- дорога

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)) {
            wakeAgain(p);
            await(p);
        }
    }

    private static void await(ServerPlayer p) {
        VillageData d = VillageData.get(p.server);
        if (d.point == null || d.arrived.contains(p.getUUID()) || dev.rezus.vivacore.builder.Builder.is(p)) return;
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
    public static boolean walk(ServerPlayer p, boolean led) {
        VillageData d = VillageData.get(p.server);
        if (d.point == null) return false;
        if (p.level().dimension() != Level.OVERWORLD || p.isSpectator() || !p.isAlive()) return true;
        if (away(p, d.point) <= VivaConfig.villageRadius()) {
            arrive(p);
            return false;
        }
        if (led) return true;
        // первая встреча: сначала кот выговорится (кота заводят не сразу — ждём его), потом ведёт
        boolean talked = !d.introduced.contains(p.getUUID());
        if (talked && !intro(p, d)) return true;
        if (guide(p, target(p.server), !talked)) ON_THE_WAY.put(p.getUUID(), true);
        return true;
    }

    /**
     * Кот после пробуждения игрока (21.12, Батыр): пугается, что «спящий» зашевелился, здоровается, рассказывает, как было
     * страшно в ночь падения, и зовёт к старосте. По строке раз в {@code village.introSeconds}. true — договорил.
     */
    static boolean intro(ServerPlayer p, VillageData d) {
        int every = VivaConfig.villageIntroSeconds();
        int[] s = INTRO.computeIfAbsent(p.getUUID(), k -> new int[]{1, 0});
        if (every > 0 && s[0] <= INTRO_LINES) {
            if (s[1] > 0) {
                s[1]--;
                return false;
            }
            if (!BoryaBridge.say(p, Component.translatable("vivacore.companion.intro." + s[0]))) return false; // кота ещё нет
            if (s[0] == 1) p.playNotifySound(SoundEvents.CAT_HISS, SoundSource.NEUTRAL, 0.8f, 1.2f);
            s[0]++;
            s[1] = every - 1;
            return false;
        }
        INTRO.remove(p.getUUID());
        d.introduced.add(p.getUUID());
        d.setDirty();
        return true;
    }

    /** Куда ведёт кот: к старосте, а без него — к точке деревни. */
    static BlockPos target(MinecraftServer server) {
        BlockPos home = Elder.home(server);
        if (home == null) return VillageData.get(server).point;
        // староста гуляет: загружен — ведём к нему самому. Незнакомого он ждёт на своём месте, туда и ведём
        net.minecraft.world.entity.Entity elder = Elder.awaited(server) ? null : Elder.entity(server);
        return elder != null ? elder.blockPosition() : home;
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
        clear(p);
        await(p);
    }

    private static void clear(ServerPlayer p) {
        VillageData d = VillageData.get(p.server);
        d.arrived.remove(p.getUUID());
        d.met.remove(p.getUUID());
        d.introduced.remove(p.getUUID());
        d.setDirty();
        ON_THE_WAY.remove(p.getUUID());
        INTRO.remove(p.getUUID());
    }

    /**
     * Первое пробуждение заново — со следующего входа ({@code /viva admin intro reset}, 21.12). До него игрок играет как
     * играл: ничего не начинается посреди захода. Знания, вещи и репутация остаются.
     */
    static void resetIntro(ServerPlayer p) {
        VillageData d = VillageData.get(p.server);
        clear(p);
        d.again.add(p.getUUID());
        d.setDirty();
    }

    /** Вход после сброса: игрок просыпается там же, где новичок (спавн мира, капсула), кот знакомится заново. */
    static boolean wakeAgain(ServerPlayer p) {
        VillageData d = VillageData.get(p.server);
        if (!d.again.remove(p.getUUID())) return false;
        clear(p); // между командой и выходом мог успеть дойти или поговорить со старостой
        ServerLevel level = p.server.overworld();
        Vec3 at = Vec3.atBottomCenterOf(p.adjustSpawnLocation(level, level.getSharedSpawnPos()));
        p.teleportTo(level, at.x, at.y, at.z, level.getSharedSpawnAngle(), 0);
        BoryaBridge.resetIntro(p);
        return true;
    }

    /** Свой кот идёт впереди до старосты (или точки). false — кота рядом нет (или старый мод кота). */
    static boolean guide(ServerPlayer p, BlockPos to, boolean say) {
        if (VivaConfig.villageLeadMinutes() == 0) return true;
        if (!BoryaBridge.lead(p, to, VivaConfig.villageLeadStop(), VivaConfig.villageLeadMinutes() * 60)) return false;
        if (say) CatReactions.village(p, "lead"); // после разговора кот уже позвал сам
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
        if (p.level().dimension() == Level.OVERWORLD && away(p, to) > VivaConfig.villageRadius()) guide(p, target(p.server), true);
        return 1;
    }
}
