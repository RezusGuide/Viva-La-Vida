package dev.rezus.vivacore.planets;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.Factions;
import dev.rezus.vivacore.builder.Builder;
import dev.rezus.vivacore.planets.PlanetData.State;
import dev.rezus.vivacore.protection.SporeGuard;
import dev.rezus.vivacore.shop.Coins;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.zhiva.ZhivaStory;
import dev.rezus.vivacore.zones.Nexus;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Заражение планет (заметки «04 Этап 2 — Космос» и 35; числа — docs/knowledge/moon-numbers.md). Планета больна на 100 % с
 * начала игры, болезнь падает от очков: за заражённых, очаги ({@link Hearths}) и станции, которым вернули воздух. Пока на планете
 * никого нет, болезнь медленно растёт — по тикам сервера. Дошла до 0 % — планета чистая навсегда. Состав планет — в данных
 * ({@link Planet}). Цена: раз в секунду, и только у планет, где кто-то есть. Номеров в «09 Тесты» нет — {@code PlanetGameTests}.
 */
public final class Planets {
    private Planets() {}

    private static volatile List<Planet> all = List.of();

    static void setAll(List<Planet> planets) {
        all = List.copyOf(planets);
    }

    /** Космос открыт. Выключен — планет для Viva Core нет: ни заражения, ни карты, ни сигнала. */
    public static boolean enabled() {
        return dev.rezus.vivacore.VivaConfig.planetsEnabled();
    }

    public static List<Planet> all() {
        return enabled() ? all : List.of();
    }

    /** Измерение планеты; null — мода с этим измерением в сборке нет. */
    @Nullable
    public static ServerLevel level(MinecraftServer server, Planet planet) {
        return server.getLevel(planet.dimension());
    }

    /** Заражаемая планета этого измерения. */
    @Nullable
    public static Planet of(@Nullable Level level) {
        if (level == null || level.isClientSide()) return null;
        for (Planet p : all()) if (p.goal() > 0 && p.dimension() == level.dimension()) return p;
        return null;
    }

    /** Любая планета Northstar, даже если её заражения у нас нет или оно выключено. */
    public static boolean alien(Level level) {
        return level.dimension().location().getNamespace().equals("northstar") || of(level) != null;
    }

    public static State state(MinecraftServer server, Planet planet) {
        return PlanetData.get(server).state(planet.id());
    }

    /** Заражение в процентах, 0…100. */
    public static double infection(MinecraftServer server, Planet planet) {
        State s = state(server, planet);
        return s.clean || planet.goal() <= 0 ? 0 : Mth.clamp(100 - s.points / planet.goal() * 100, 0, 100);
    }

    /** Число для игрока: 0 — только у чистой планеты. */
    static int percent(double infection) {
        return Mth.ceil(infection - 1e-6);
    }

    public static boolean clean(MinecraftServer server, Planet planet) {
        return planet.goal() <= 0 || state(server, planet).clean;
    }

    /**
     * Какая планета закрывает дорогу к этой: первая неочищенная раньше неё; null — лететь можно. Домой — всегда. Планеты, о которой в
     * данных ещё ничего нет, ждать дольше всех: пока не очищены все известные. Измерения не из космоса нас не касаются.
     */
    @Nullable
    static Planet barrier(MinecraftServer server, ResourceKey<Level> to) {
        if (to == Level.OVERWORLD || !to.location().getNamespace().equals("northstar") && all().stream().noneMatch(p -> p.dimension() == to)) return null;
        for (Planet p : all()) {
            if (p.dimension() == to) return null;
            if (level(server, p) != null && !clean(server, p)) return p;
        }
        return null;
    }

    /** Открыта ли дорога туда вообще (planets.open). Домой — всегда; измерения не из космоса нас не касаются (Мыслитель, 1.01). */
    static boolean reachable(ResourceKey<Level> to) {
        return to == Level.OVERWORLD || !to.location().getNamespace().equals("northstar") || VivaConfig.planetsOpen().contains(to.location().toString());
    }

    // ---------------------------------------------------------------- подключение

    public static void register(IEventBus bus) {
        bus.addListener((AddReloadListenerEvent e) -> e.addListener(new Planet.Loader()));
        bus.addListener(Planets::onServerTick);
        bus.addListener(EventPriority.LOWEST, Planets::onDeath);
        bus.addListener(Planets::onTarget);
        bus.addListener(Planets::onFight);
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) payDebts(p);
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) forget(p);
        });
        bus.addListener((ServerStoppedEvent e) -> {
            BARS.clear();
            LANDINGS.clear();
            RocketPilot.SEATS.clear();
            PlanetMobs.reset();
            Hearths.reset();
        });
        PlanetReturn.register(bus);
        RocketRiders.register(bus);
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 7 || server instanceof GameTestServer) return;
        for (Planet planet : all()) {
            ServerLevel level = level(server, planet);
            if (level == null || planet.goal() <= 0) continue;
            second(level, planet);
        }
        signal(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            bar(p);
            home(p);
        }
    }

    /** Последняя стадия открыта: один раз за игру. */
    static void signal(MinecraftServer server) {
        PlanetData d = PlanetData.get(server);
        if (d.signal || all().isEmpty() || ServerStage.get(server) < VivaConfig.planetsStage() || server.getPlayerList().getPlayers().isEmpty()) return;
        d.signal = true;
        d.setDirty();
        server.getPlayerList().broadcastSystemMessage(Component.translatable("vivacore.space.signal"), false);
    }

    private static final String AWAY = "vivacore_planet_away";

    /** Запоминаем, где был; вернулся на Землю — кот встречает, как только окажется рядом. Смерть там тоже считается дорогой домой. */
    private static void home(ServerPlayer p) {
        if (p.server.getTickCount() % 100 >= 20) return;
        var kept = p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        for (Planet planet : all()) {
            if (planet.dimension() != p.level().dimension() || kept.getString(AWAY).equals(planet.id())) continue;
            kept.putString(AWAY, planet.id());
            p.getPersistentData().put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, kept);
        }
        if (p.level().dimension() == Level.OVERWORLD && kept.contains(AWAY) && dev.rezus.vivacore.companion.CatReactions.home(p, kept.getString(AWAY))) kept.remove(AWAY);
    }

    /** Что Живе пора сказать о планетах: очищена, вернулся с неё; null — нечего. */
    @Nullable
    public static String zhivaLine(ServerPlayer p, java.util.Set<String> said) {
        for (Planet planet : all()) {
            if (planet.goal() <= 0 || level(p.server, planet) == null) continue;
            if (!said.contains(planet.id() + ".clean") && clean(p.server, planet)) return planet.id() + ".clean";
            // ракета ещё падает — о посадке говорить рано
            if (p.level().dimension() == Level.OVERWORLD && p.onGround() && !p.isPassenger() && said.contains(planet.id() + ".arrive") && !said.contains(planet.id() + ".home")) return planet.id() + ".home";
        }
        return null;
    }

    /** Одна секунда планеты. */
    static void second(ServerLevel level, Planet planet) {
        MinecraftServer server = level.getServer();
        State s = state(server, planet);
        PlanetBreaker.second(level, planet, s);
        List<ServerPlayer> here = here(level);
        LANDINGS.entrySet().removeIf(e -> e.getValue().planet.equals(planet.id()) && here.stream().noneMatch(p -> p.getUUID().equals(e.getKey())));
        if (here.isEmpty()) {
            if (!s.clean) grow(server, planet, 20);
            PlanetMobs.empty(level, planet);
            return;
        }
        for (ServerPlayer p : here) {
            landing(p, planet);
            SuitWear.check(p);
        }
        if (s.clean) {
            PlanetMobs.sweep(level);
            if (server.getTickCount() % 100 < 20) Nexus.fade(level);
            return;
        }
        if (infection(server, planet) > s.told + 0.5) {
            s.told = infection(server, planet);
            for (ServerPlayer p : here) p.displayClientMessage(Component.translatable("vivacore.planets." + planet.id() + ".holds"), true);
        }
        Hearths.second(level, planet, s, here);
        PlanetMobs.second(level, planet, s, here);
    }

    /** Игроки, которые правда тут: живые, не в творческом и не наблюдатели. */
    static List<ServerPlayer> here(ServerLevel level) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (p.isAlive() && !Builder.untouchable(p)) out.add(p);
        return out;
    }

    // ---------------------------------------------------------------- прилёт

    /** Прилёт: когда и где встал на ноги. down = 0 — ещё спускается. */
    static final class Landing {
        final String planet;
        int waited;
        /** Сел и уже кого-то ударил: поблажки больше нет. */
        boolean fought;
        long down;
        BlockPos pos = BlockPos.ZERO;

        Landing(String planet) {
            this.planet = planet;
        }
    }

    static final Map<UUID, Landing> LANDINGS = new HashMap<>();

    private static void landing(ServerPlayer p, Planet planet) {
        Landing l = LANDINGS.computeIfAbsent(p.getUUID(), u -> new Landing(planet.id()));
        if (l.down != 0) return;
        // ракета спускается около минуты; кто завис в ней дольше — тоже прилетел
        if ((p.isPassenger() || !p.onGround()) && ++l.waited < 90) return;
        l.down = Math.max(1, p.serverLevel().getGameTime());
        l.pos = p.blockPosition();
        landed(p, planet);
    }

    static void landed(ServerPlayer p, Planet planet) {
        State s = state(p.server, planet);
        if (!s.clean) Hearths.first(p.serverLevel(), planet, s, p.blockPosition());
        if (!ZhivaStory.first(p, "planet." + planet.id())) return;
        ZhivaStory.landed(p, planet.id());
        p.sendSystemMessage(Component.translatable("vivacore.planets." + planet.id() + ".arrive"));
        if (!s.clean) p.sendSystemMessage(Component.translatable("vivacore.planets." + planet.id() + ".goal"));
    }

    /** Рядом с местом посадки первые минуты никто не появляется. */
    static boolean landingSafe(ServerLevel level, BlockPos pos) {
        long now = level.getGameTime();
        double r = VivaConfig.planetsLandingSafe();
        for (ServerPlayer p : level.players()) {
            Landing l = LANDINGS.get(p.getUUID());
            if (l == null) continue;
            if (l.down == 0) {
                if (p.blockPosition().atY(0).distSqr(pos.atY(0)) < r * r) return true;
            } else if (now - l.down < VivaConfig.planetsLandingSafeSeconds() * 20L && l.pos.distSqr(pos) < r * r) return true;
        }
        return false;
    }

    /** Игрок только что сел и сам ещё никого не тронул: заражённые его не выбирают целью. */
    static boolean landingTruce(ServerPlayer p) {
        Landing l = LANDINGS.get(p.getUUID());
        return l != null && !l.fought && (l.down == 0 || p.serverLevel().getGameTime() - l.down < VivaConfig.planetsLandingSafeSeconds() * 20L);
    }

    private static void onTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e) {
        if (!LANDINGS.isEmpty() && e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && landingTruce(p)
                && dev.rezus.vivacore.protection.SporeGuard.isSporeType(e.getEntity().getType())) e.setCanceled(true);
    }

    /** Ударил сам — рукой или снарядом. Имплант бьёт без игрока (indirectMagic), это не драка (геймдизайнер, 31.12). */
    static boolean ownHand(net.minecraft.world.damagesource.DamageSource s, ServerPlayer p) {
        return !s.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)
                && (s.getDirectEntity() == p || s.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile);
    }

    private static void onFight(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
        if (!LANDINGS.isEmpty() && e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p && ownHand(e.getSource(), p)) {
            Landing l = LANDINGS.get(p.getUUID());
            if (l != null) l.fought = true;
        }
    }

    private static void forget(ServerPlayer p) {
        LANDINGS.remove(p.getUUID());
        ServerBossEvent bar = BARS.remove(p.getUUID());
        if (bar != null) bar.removeAllPlayers();
        PlanetReturn.forget(p);
    }

    // ---------------------------------------------------------------- очки

    /** Болезнь растёт, пока на планете никого. */
    static void grow(MinecraftServer server, Planet planet, int ticks) {
        State s = state(server, planet);
        if (s.clean || s.points <= 0) return;
        double perTick = planet.goal() / 100 / Math.max(1, VivaConfig.planetsRegrowDays() * 24000);
        s.points = Math.max(0, s.points - perTick * ticks);
        double now = infection(server, planet);
        if (now >= s.told + VivaConfig.planetsRegrowTell()) {
            s.told = now;
            server.getPlayerList().broadcastSystemMessage(Component.translatable("vivacore.planets." + planet.id() + ".grows", percent(now)), false);
        }
        PlanetData.get(server).setDirty();
    }

    /** Сколько очков за этого моба; 0 — нет в таблице. */
    public static int worth(EntityType<?> type) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        for (String row : VivaConfig.planetsPoints()) {
            int eq = row.indexOf('=');
            if (eq < 0) continue;
            for (String t : row.substring(eq + 1).split("\\|")) {
                String name = t.trim();
                if ((name.indexOf(':') < 0 ? "spore:" + name : name).equals(id)) {
                    try {
                        return Integer.parseInt(row.substring(0, eq).trim());
                    } catch (NumberFormatException e) {
                        return 0;
                    }
                }
            }
        }
        return 0;
    }

    /** Урон, за который очков нет: холод, удушье, падение, вода, /kill. */
    static boolean honest(DamageSource source) {
        var key = source.typeHolder().unwrapKey();
        return key.isEmpty() || !VivaConfig.planetsNoScore().contains(key.get().location().toString());
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        Planet planet = of(level);
        if (planet == null) return;
        died(level, planet, event.getEntity(), event.getSource(), near(level, event.getEntity().blockPosition()));
    }

    static void died(ServerLevel level, Planet planet, Entity e, DamageSource source, List<ServerPlayer> near) {
        State s = state(level.getServer(), planet);
        PlanetMobs.died(planet, s, e);
        boolean counts = honest(source) && !near.isEmpty();
        Hearths.died(level, planet, s, e, counts ? near : List.of());
        if (counts) score(level.getServer(), planet, worth(e.getType()), near);
    }

    static List<ServerPlayer> near(ServerLevel level, BlockPos pos) {
        double r = VivaConfig.planetsScoreDistance();
        List<ServerPlayer> out = here(level);
        out.removeIf(p -> p.blockPosition().distSqr(pos) > r * r);
        return out;
    }

    /** Добавить очки. who — кто был рядом: им положены награды порогов. */
    public static void score(MinecraftServer server, Planet planet, double points, List<ServerPlayer> who) {
        State s = state(server, planet);
        if (s.clean || points <= 0 || planet.goal() <= 0) return;
        for (ServerPlayer p : who) s.earned.add(p.getUUID());
        s.points = Math.min(planet.goal(), s.points + points);
        thresholds(server, planet, s);
        s.told = Math.min(s.told, infection(server, planet));
        PlanetData.get(server).setDirty();
    }

    private static void thresholds(MinecraftServer server, Planet planet, State s) {
        double now = 100 - s.points / planet.goal() * 100;
        for (int at : new int[] {75, 50, 25, 0}) {
            if (now > at + 1e-6 || !s.passed.add(at)) continue;
            if (at == 0) s.clean = true;
            VivaCore.LOGGER.info("Viva Core: {} — заражение {} %", planet.id(), at);
            server.getPlayerList().broadcastSystemMessage(Component.translatable("vivacore.planets." + planet.id() + (at == 0 ? ".clean" : "." + at)), false);
            if (at > 0 && planet.calamities().containsKey(at)) s.calamities.add(at);
            if (planet.rewards().containsKey(at)) for (UUID u : s.earned) s.owed.computeIfAbsent(u, k -> new ArrayList<>()).add(at);
        }
        if (s.clean) {
            s.calamities.clear();
            PlanetMobs.clean(level(server, planet), planet);
        }
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) payDebts(p);
    }

    // ---------------------------------------------------------------- награды

    static void payDebts(ServerPlayer p) {
        for (Planet planet : all()) {
            List<Integer> owed = state(p.server, planet).owed.remove(p.getUUID());
            if (owed == null) continue;
            for (int at : owed) for (String row : planet.rewards().getOrDefault(at, List.of())) pay(p, planet, row);
            p.displayClientMessage(Component.translatable("vivacore.planets.reward", planet.title()), false);
            PlanetData.get(p.server).setDirty();
        }
    }

    /** «spurs 32», «trophy мод:предмет» или «мод:предмет количество». Предмета в сборке нет — молча мимо. */
    private static void pay(ServerPlayer p, Planet planet, String row) {
        String[] w = row.trim().split("\\s+");
        if (w[0].equals("spurs")) {
            Coins.give(p, Integer.parseInt(w[1]));
            return;
        }
        boolean trophy = w[0].equals("trophy");
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(trophy ? w[1] : w[0]));
        if (item == Items.AIR) return;
        int left = trophy || w.length < 2 ? 1 : Integer.parseInt(w[1]);
        while (left > 0) {
            ItemStack stack = new ItemStack(item);
            stack.setCount(Math.min(left, stack.getMaxStackSize()));
            left -= stack.getCount();
            if (trophy) {
                stack.set(DataComponents.CUSTOM_NAME, Component.translatable("vivacore.planets." + planet.id() + ".trophy", p.getGameProfile().getName()));
                stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            }
            if (!p.getInventory().add(stack)) p.drop(stack, false);
        }
    }

    // ---------------------------------------------------------------- Spore на планете

    /** Не пускать ли сущность Spore на планету ({@link SporeGuard}). После победы на Земле здесь болезнь живёт своей жизнью. */
    public static boolean refuses(ServerLevel level, Planet planet, Entity e, boolean saved) {
        State s = state(level.getServer(), planet);
        if (s.clean) return true;
        if (dev.rezus.vivacore.orion.Early.isProto(e)) return !PlanetMobs.last(planet, e.getTags());
        if (!saved && !e.getTags().contains(PlanetMobs.TAG) && PlanetMobs.crowded(level, planet, e)) return true;
        if (saved || e.getTags().contains(PlanetMobs.TAG) || e.getTags().contains(Hearths.TAG)) return false;
        if (dev.rezus.vivacore.zones.Front.grows(e.getType())) return !Hearths.grows(s, e.blockPosition());
        return e instanceof net.minecraft.world.entity.Mob && Factions.isSporeMob(e) && PlanetMobs.full(planet);
    }

    /** Может ли заражаться блок: только у живого очага. */
    public static boolean infects(ServerLevel level, Planet planet, BlockPos pos) {
        State s = state(level.getServer(), planet);
        return !s.clean && Hearths.grows(s, pos) && !dev.rezus.vivacore.shield.Shields.covers(level, pos);
    }

    // ---------------------------------------------------------------- полоса и карта

    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();

    private static void bar(ServerPlayer p) {
        Planet planet = of(p.level());
        ServerBossEvent bar = BARS.get(p.getUUID());
        if (planet == null) {
            if (bar != null) {
                bar.removeAllPlayers();
                BARS.remove(p.getUUID());
            }
            return;
        }
        double now = infection(p.server, planet);
        Component text = clean(p.server, planet) ? Component.translatable("vivacore.planets.bar.clean", planet.title())
                : Component.translatable("vivacore.planets.bar", planet.title(), percent(now));
        Component hearth = clean(p.server, planet) ? null : Hearths.arrow(p, planet, "vivacore.planets.bar.hearth");
        if (hearth != null) text = Component.empty().append(text).append(hearth);
        if (bar == null) {
            bar = new ServerBossEvent(text, BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_20);
            BARS.put(p.getUUID(), bar);
        }
        bar.setName(text);
        bar.setProgress((float) (now / 100));
        bar.setColor(clean(p.server, planet) ? BossEvent.BossBarColor.WHITE : BossEvent.BossBarColor.GREEN);
        if (!bar.getPlayers().contains(p)) {
            bar.removeAllPlayers();
            bar.addPlayer(p);
        }
    }

    /** Строки карты неба для игрока. */
    static List<Component> map(MinecraftServer server, @Nullable ServerPlayer p) {
        List<Component> out = new ArrayList<>();
        if (ServerStage.get(server) < VivaConfig.planetsStage()) {
            out.add(Component.translatable("vivacore.planets.map.locked"));
            return out;
        }
        out.add(Component.translatable("vivacore.planets.map.title").withStyle(ChatFormatting.BOLD));
        boolean sick = !dev.rezus.vivacore.zones.Nexus.saved(server);
        out.add(mark(Component.translatable(sick ? "vivacore.planets.map.earth.sick" : "vivacore.planets.map.earth"), p, Level.OVERWORLD));
        boolean open = true;
        for (Planet planet : all()) {
            ServerLevel level = level(server, planet);
            if (level == null) continue;
            if (!open || !reachable(planet.dimension())) {
                open = false; // дальше закрытой не зовём, даже если она уже очищена
                out.add(Component.translatable("vivacore.planets.map.unknown").withStyle(ChatFormatting.DARK_GRAY));
                continue;
            }
            double now = infection(server, planet);
            MutableComponent row = clean(server, planet) ? Component.translatable("vivacore.planets.map.row.clean", planet.title())
                    : Component.translatable(state(server, planet).points > 0 && here(level).isEmpty() ? "vivacore.planets.map.row.grows" : "vivacore.planets.map.row",
                            planet.title(), percent(now));
            out.add(mark(row, p, planet.dimension()));
            Component arrow = p != null && of(p.level()) == planet && !clean(server, planet) ? Hearths.arrow(p, planet, "vivacore.planets.map.hearth") : null;
            if (arrow != null) out.add(arrow);
            Component station = p != null && of(p.level()) == planet ? Hearths.station(p, planet) : null;
            if (station != null) out.add(station);
            // дорога дальше — только когда эта планета чистая
            open = clean(server, planet);
        }
        boolean ill = all().stream().anyMatch(q -> q.goal() > 0 && level(server, q) != null && reachable(q.dimension()) && !clean(server, q));
        if (ill) out.add(Component.translatable("vivacore.planets.map.hint").withStyle(ChatFormatting.GRAY));
        return out;
    }

    private static Component mark(MutableComponent row, @Nullable ServerPlayer p, net.minecraft.resources.ResourceKey<Level> dimension) {
        return p != null && p.level().dimension() == dimension ? row.append(" ").append(Component.translatable("vivacore.planets.map.here")) : row;
    }

    /** /viva map — любому игроку. */
    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("map").executes(ctx -> {
            for (Component line : map(ctx.getSource().getServer(), ctx.getSource().getPlayer())) ctx.getSource().sendSuccess(() -> line, false);
            return 1;
        });
    }

    public static LiteralArgumentBuilder<CommandSourceStack> returnCommand() {
        return PlanetReturn.command();
    }

    /** Половина планеты чистая — кислород скафандра на ней тратится через раз. */
    public static boolean easyAir(Level level) {
        Planet planet = of(level);
        return planet != null && level.getGameTime() % 40 >= 20 && infection(level.getServer(), planet) <= 50;
    }

    /** Оператор: /viva admin planet &lt;планета&gt; add &lt;очки&gt; | reset. */
    public static LiteralArgumentBuilder<CommandSourceStack> admin() {
        return Commands.literal("planet").requires(src -> src.hasPermission(VivaConfig.knowledgeCommandPermission()))
                .then(Commands.argument("planet", StringArgumentType.word())
                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(all().stream().map(Planet::id), b))
                        .executes(ctx -> {
                            Planet planet = byId(StringArgumentType.getString(ctx, "planet"));
                            return planet == null ? 0 : report(ctx.getSource(), planet);
                        })
                        .then(Commands.literal("add").then(Commands.argument("points", DoubleArgumentType.doubleArg(0)).executes(ctx -> {
                            Planet planet = byId(StringArgumentType.getString(ctx, "planet"));
                            if (planet == null) return 0;
                            ServerPlayer p = ctx.getSource().getPlayer();
                            score(ctx.getSource().getServer(), planet, DoubleArgumentType.getDouble(ctx, "points"), p == null ? List.of() : List.of(p));
                            return report(ctx.getSource(), planet);
                        })))
                        .then(Commands.literal("reset").executes(ctx -> {
                            Planet planet = byId(StringArgumentType.getString(ctx, "planet"));
                            if (planet == null) return 0;
                            PlanetData.get(ctx.getSource().getServer()).forget(planet.id());
                            return report(ctx.getSource(), planet);
                        })));
    }

    private static int report(CommandSourceStack src, Planet planet) {
        src.sendSuccess(() -> Component.translatable("vivacore.planets.map.row", planet.title(), percent(infection(src.getServer(), planet))), true);
        return 1;
    }

    @Nullable
    static Planet byId(String id) {
        for (Planet p : all()) if (p.id().equals(id)) return p;
        return null;
    }
}
