package dev.rezus.vivacore.builder;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.compat.BoryaBridge;
import dev.rezus.vivacore.home.HomeData;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Кот-строитель (заметка 29, Р2): отдельный аккаунт Батыра, принимает дома и стройки. Роль — по нику из
 * {@code builder.nicks}, а не по правам оператора. Для игры он не участник: его знания не идут в испытание и пороги событий,
 * армия, события и мобы его не замечают, кота, записку и дорогу к деревне он не получает, среди игроков без дома его нет.
 * Имя над головой — из lang. Номера в «09 Тесты» нет — {@code BuilderGameTests}.
 */
public final class Builder {
    private Builder() {}

    public static void register(IEventBus bus) {
        Papers.register(bus);
        HomeTrial.register(bus);
        // имя — и на сервере (чат), и на клиенте (над головой): список ников приходит клиенту с конфигом сервера
        bus.addListener((PlayerEvent.NameFormat e) -> {
            if (is(e.getEntity())) e.setDisplayname(name());
        });
        bus.addListener((PlayerEvent.TabListNameFormat e) -> {
            if (is(e.getEntity())) e.setDisplayName(name());
        });
        bus.addListener((LivingChangeTargetEvent e) -> {
            if (e.getNewAboutToBeSetTarget() instanceof Player p && is(p)) e.setCanceled(true);
        });
        // кот заводится на клиенте по имени; строителю его просто не пускаем в мир
        bus.addListener((EntityJoinLevelEvent e) -> {
            if (e.getLevel().getServer() == null || !BoryaBridge.isCat(e.getEntity())) return;
            UUID owner = BoryaBridge.owner(e.getEntity());
            if (owner != null && is(e.getLevel().getServer(), owner)) e.setCanceled(true);
        });
    }

    public static Component name() {
        return Component.translatable("vivacore.builder.name");
    }

    public static boolean is(@Nullable Player p) {
        return p != null && nick(p.getGameProfile().getName());
    }

    static boolean nick(@Nullable String name) {
        if (name == null) return false;
        for (String s : VivaConfig.builderNicks()) if (s.trim().equalsIgnoreCase(name)) return true;
        return false;
    }

    /** Строитель ли это; игрока может не быть в сети. Без запросов в интернет: только то, что сервер уже знает. */
    public static boolean is(MinecraftServer server, UUID id) {
        List<? extends String> nicks = VivaConfig.builderNicks();
        if (nicks.isEmpty()) return false;
        ServerPlayer online = server.getPlayerList().getPlayer(id);
        if (online != null) return is(online);
        for (String s : nicks) if (UUIDUtil.createOfflinePlayerUUID(s.trim()).equals(id)) return true;
        if (nick(HomeData.get(server).knownNames().get(id))) return true;
        var cache = server.getProfileCache();
        return cache != null && cache.get(id).map(g -> nick(g.getName())).orElse(false);
    }

    /** Кого не трогают враги и события: творческий режим, наблюдатель, строитель. */
    public static boolean untouchable(Player p) {
        return p.isCreative() || p.isSpectator() || is(p);
    }

    /** Сколько в игре настоящих игроков, без строителя. */
    public static int players(MinecraftServer server) {
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (!is(p)) n++;
        return n;
    }
}
