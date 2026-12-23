package dev.rezus.vivacore.builder;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.knowledge.StageTrial;
import dev.rezus.vivacore.village.npc.PlayerHomes;
import dev.rezus.vivacore.village.npc.Population;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Бумаги строителя: заполнить бланк, поставить печать, вернуть «почти», выдать потерянную снова. Всё проверяет сервер:
 * экран может прислать что угодно. Место — где строитель открыл бланк, а не то, что прислал клиент.
 */
public final class Papers {
    private Papers() {}

    /** Название дома на бумаге. */
    public static final int TITLE_MAX = 40;
    /** Сколько имён помещается на бумаге стройки. */
    private static final int BUILDERS_MAX = 16;
    private static final int PLAYERS_IN_FORM = 60;

    /** Открытый бланк: где и по какой заявке (0 — без заявки). */
    record Session(GlobalPos pos, int request) {}

    static final Map<UUID, Session> SESSIONS = new HashMap<>();

    /** Заполненный бланк. target — id стройки. */
    public record Draft(Paper.Kind kind, String target, List<UUID> members, String title, int marks, String note, boolean stamp) {}

    static void register(IEventBus bus) {
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            if (Builder.is(p)) kit(p);
            else tellUnread(p);
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SESSIONS.remove(e.getEntity().getUUID()));
        bus.addListener((ServerStoppedEvent e) -> SESSIONS.clear());
    }

    /** Бланк и печать всегда при строителе. */
    static void kit(ServerPlayer p) {
        for (var item : List.of(BuilderItems.BLANK, BuilderItems.STAMP)) {
            if (p.getInventory().countItem(item.get()) == 0) ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(item.get()));
        }
        waiting(p);
    }

    /**
     * При входе строителю — не только число, а список с координатами (23.12, агент деревни): заявки и стройки, что ждут печати,
     * а строителя к ним не звали. До {@link #SHOWN} строк, остальное — в окне по Shift + ПКМ.
     */
    public static void waiting(ServerPlayer p) {
        PapersData d = PapersData.get(p.server);
        List<Component> rows = new java.util.ArrayList<>();
        for (PapersData.Request r : d.requests) rows.add(Component.translatable("vivacore.builder.requests.row", r.title(), r.name(), at(r.pos())));
        for (Works.Work w : Works.handler.pending(p.server)) {
            if (w.pos() != null && !Requests.workWaiting(p.server, w.id())) rows.add(Component.translatable("vivacore.builder.requests.uncalled", w.title(), at(w.pos())));
        }
        if (rows.isEmpty()) return;
        p.sendSystemMessage(Component.translatable("vivacore.builder.requests.waiting", rows.size()));
        rows.stream().limit(SHOWN).forEach(p::sendSystemMessage);
        if (rows.size() > SHOWN) p.sendSystemMessage(Component.translatable("vivacore.builder.requests.more", rows.size() - SHOWN));
    }

    private static final int SHOWN = 8;

    private static Component at(net.minecraft.core.GlobalPos pos) {
        var b = pos.pos();
        return Component.literal(b.getX() + " " + b.getY() + " " + b.getZ());
    }

    private static boolean has(ServerPlayer p, net.minecraft.world.item.Item item) {
        return p.getInventory().countItem(item) > 0;
    }

    // ---------------------------------------------------------------- бланк

    /** ПКМ бланком. */
    public static void openBlank(ServerPlayer p) {
        if (!Builder.is(p)) {
            p.displayClientMessage(Component.translatable("vivacore.builder.error.not_builder"), true);
            return;
        }
        PapersData d = PapersData.get(p.server);
        PapersData.Request near = Requests.near(p);
        BlockPos bed = HouseScan.bed(p.serverLevel(), near == null ? p.blockPosition() : near.pos().pos(), 16);
        BlockPos home = near != null ? near.pos().pos() : bed != null ? bed : p.blockPosition();
        GlobalPos pos = GlobalPos.of(p.level().dimension(), home);
        SESSIONS.put(p.getUUID(), new Session(pos, near == null ? 0 : near.id()));
        BuilderNetwork.send(p, form(p, d, near, pos, HouseScan.near(p.serverLevel(), p.blockPosition(), bed)));
    }

    static BuilderNetwork.Form form(ServerPlayer p, PapersData d, @Nullable PapersData.Request near, GlobalPos pos, HouseScan.Result scan) {
        MinecraftServer server = p.server;
        HomeData homes = HomeData.get(server);
        List<BuilderNetwork.Who> who = new ArrayList<>();
        homes.knownNames().forEach((id, name) -> {
            if (!Builder.is(server, id)) who.add(new BuilderNetwork.Who(id, name, homes.homeOf(id).isPresent()));
        });
        who.sort(Comparator.comparing((BuilderNetwork.Who w) -> server.getPlayerList().getPlayer(w.id()) == null)
                .thenComparing(w -> -d.seen.getOrDefault(w.id(), 0L)).thenComparing(BuilderNetwork.Who::name));
        List<UUID> members = new ArrayList<>();
        Paper.Kind kind = near == null ? Paper.Kind.HOME : near.kind();
        PapersData.Entry last = near == null ? null : last(d, near);
        if (last != null) members.addAll(last.members()); // «почти» в прошлый раз — начнём с него
        else if (near != null) members.add(near.by());
        if (near == null) { // пришёл сам: дом с записью рядом
            for (HomeData.Home h : homes.all()) {
                boolean here = h.walls() != null ? pos.dimension() == net.minecraft.world.level.Level.OVERWORLD && h.walls().near(pos.pos(), 3)
                        : h.pos() != null && h.pos().dimension() == pos.dimension() && h.pos().pos().distSqr(pos.pos()) < 24 * 24;
                if (here) members.addAll(h.members());
            }
        }
        MoveIn.Walk walk = MoveIn.handler.walk(p.serverLevel(), pos.pos());
        return new BuilderNetwork.Form(kind, near == null ? "" : near.target(), new LinkedHashSet<>(members).stream().toList(),
                last != null && kind != Paper.Kind.BUILDING && last.paper().title().getContents() instanceof net.minecraft.network.chat.contents.PlainTextContents
                        ? last.paper().title().getString() : "",
                last == null ? 0 : last.paper().marks(), who.subList(0, Math.min(PLAYERS_IN_FORM, who.size())),
                Works.handler.pending(server).stream().map(w -> new BuilderNetwork.Row(w.id(), w.title())).toList(), scan,
                walk != null && walk.ok(), walk == null ? Component.translatable("vivacore.builder.walk.none") : walk.reason(),
                has(p, BuilderItems.STAMP.get()), d.requests.size(), VivaConfig.homeMaxMembers(), VivaConfig.builderNoteLength());
    }

    /** Прошлая бумага «почти» по этой заявке. */
    @Nullable
    private static PapersData.Entry last(PapersData d, PapersData.Request r) {
        for (int i = d.papers.size() - 1; i >= 0; i--) {
            PapersData.Entry e = d.papers.get(i);
            if (e.paper().stamped() || e.paper().kind() != r.kind()) continue;
            if (r.kind() == Paper.Kind.BUILDING ? e.target().equals(r.target()) : e.members().contains(r.by())) return e;
        }
        return null;
    }

    // ---------------------------------------------------------------- печать и «почти»

    /** Подписать бланк или вернуть. @return почему нельзя; null — готово */
    @Nullable
    public static Component issue(ServerPlayer p, Draft draft) {
        MinecraftServer server = p.server;
        if (!Builder.is(p)) return error("not_builder");
        Session s = SESSIONS.get(p.getUUID());
        if (s == null || !has(p, BuilderItems.BLANK.get())) return error("no_blank");
        if (s.pos().dimension() != p.level().dimension()
                || s.pos().pos().distSqr(p.blockPosition()) > Math.pow(VivaConfig.builderRequestRadius() + 16, 2)) return error("too_far");
        if (draft.stamp() && !has(p, BuilderItems.STAMP.get())) return error("no_stamp");

        Paper.Kind kind = draft.kind();
        Map<UUID, String> known = HomeData.get(server).knownNames();
        List<UUID> members = kind == Paper.Kind.MOVE_IN ? List.of() : new LinkedHashSet<>(draft.members()).stream().toList();
        for (UUID id : members) if (!known.containsKey(id) || Builder.is(server, id)) return error("unknown_player");
        if (kind == Paper.Kind.HOME && members.isEmpty()) return error("no_members");
        int max = kind == Paper.Kind.HOME ? VivaConfig.homeMaxMembers() : BUILDERS_MAX;
        if (members.size() > max) return Component.translatable("vivacore.builder.error.too_many", max);

        Component title;
        Works.Work work = null;
        GlobalPos pos = s.pos();
        String name = clean(draft.title(), TITLE_MAX);
        if (kind == Paper.Kind.BUILDING) {
            work = Works.find(server, draft.target());
            if (work == null) return error("no_work");
            title = work.title();
            if (work.pos() != null) pos = work.pos();
        } else {
            title = name.isEmpty() ? Component.translatable("vivacore.paper.home.name.none") : Component.literal(name);
        }
        if (kind == Paper.Kind.MOVE_IN && draft.stamp()) {
            MoveIn.Walk walk = MoveIn.handler.walk(p.serverLevel(), pos.pos());
            if (walk == null) return Component.translatable("vivacore.builder.walk.none");
            if (!walk.ok()) return walk.reason();
        }
        String note = Notes.known(draft.note()) ? draft.note() : clean(draft.note(), VivaConfig.builderNoteLength());

        PapersData d = PapersData.get(server);
        Paper paper = new Paper(d.nextId++, kind, title, members.stream().map(known::get).toList(), draft.marks() & kind.mask(), note, draft.stamp());
        List<UUID> offline = members.stream().filter(id -> server.getPlayerList().getPlayer(id) == null).toList();
        d.put(new PapersData.Entry(paper, members, work == null ? "" : work.id(), Optional.of(pos), offline));
        PapersData.Request r = d.request(s.request());
        if (r != null && r.kind() == kind && (kind != Paper.Kind.HOME || members.contains(r.by()))
                && (kind != Paper.Kind.BUILDING || r.target().equals(draft.target()))) d.requests.remove(r);
        d.setDirty();
        SESSIONS.remove(p.getUUID());
        VivaCore.LOGGER.info("Viva Core: строитель {} — бумага {} №{} «{}» для {}: {}", p.getGameProfile().getName(), kind.id, paper.id(), title.getString(),
                paper.names(), paper.stamped() ? "печать" : "почти");

        // по бумаге на жильца: строитель раздаёт их сам
        for (int i = 0; i < Math.max(1, kind == Paper.Kind.HOME ? members.size() : 1); i++) ItemHandlerHelper.giveItemToPlayer(p, stack(paper));
        p.level().playSound(null, p.blockPosition(), draft.stamp() ? SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT : SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.8f);
        if (paper.stamped()) stamped(p, paper, members, pos, work);
        else {
            for (UUID id : members) tell(server.getPlayerList().getPlayer(id), paper);
            if (work != null) Works.handler.returned(server, work.id(), paper);
        }
        return null;
    }

    private static void stamped(ServerPlayer cat, Paper paper, List<UUID> members, GlobalPos pos, @Nullable Works.Work work) {
        MinecraftServer server = cat.server;
        switch (paper.kind()) {
            case HOME -> {
                // дом сразу и для гостей, и для подселённых жителей; отметка игрока на этом же доме — та же запись
                HomeData.Home home = HomeData.get(server).stamp(members, pos, PlayerHomes.find(cat.serverLevel(), pos.pos()));
                Population.rebuilt(server.overworld());
                if (home.walls() == null) cat.sendSystemMessage(Component.translatable("vivacore.builder.stamped.no_walls"));
                server.getPlayerList().broadcastSystemMessage(Component.translatable("vivacore.builder.stamped.home", paper.title()), false);
                StageTrial.advanceIfReady(server);
            }
            case BUILDING -> Works.handler.accepted(server, work.id(), paper);
            case MOVE_IN -> MoveIn.handler.accepted(cat.serverLevel(), pos.pos(), paper);
        }
    }

    private static Component error(String key) {
        return Component.translatable("vivacore.builder.error." + key);
    }

    /** Без знаков форматирования и переносов, не длиннее max. */
    static String clean(String s, int max) {
        String t = StringUtil.filterText(s).replaceAll("\\s+", " ").strip();
        return t.length() <= max ? t : t.substring(0, max).strip();
    }

    public static ItemStack stack(Paper paper) {
        ItemStack s = new ItemStack(BuilderItems.PAPER.get());
        s.set(BuilderItems.CONTENT.get(), paper);
        return s;
    }

    // ---------------------------------------------------------------- жильцам

    /** Сказать жильцу о его бумаге. */
    private static void tell(@Nullable ServerPlayer p, Paper paper) {
        if (p == null) return;
        p.sendSystemMessage(paper.stamped() ? Component.translatable("vivacore.builder.stamped.home", paper.title())
                : Component.translatable("vivacore.builder.returned", Builder.name()));
    }

    /** Кого не было в игре, узнают при входе; бумагу отдаст староста. */
    static void tellUnread(ServerPlayer p) {
        PapersData d = PapersData.get(p.server);
        for (int i = 0; i < d.papers.size(); i++) {
            PapersData.Entry e = d.papers.get(i);
            if (!e.unread().contains(p.getUUID())) continue;
            tell(p, e.paper());
            p.sendSystemMessage(Component.translatable("vivacore.builder.at_elder"));
            d.papers.set(i, e.read(p.getUUID()));
            d.setDirty();
        }
    }

    /** Есть ли у старосты бумага для этого игрока: она выдана, а в сумке её нет. */
    public static boolean lost(ServerPlayer p) {
        PapersData.Entry e = PapersData.get(p.server).home(p.getUUID());
        // печать сняли командой home remove — бумага больше не действует
        if (e == null || e.paper().stamped() && HomeData.get(p.server).homeOf(p.getUUID()).isEmpty()) return false;
        for (ItemStack s : p.getInventory().items) if (e.paper().equals(s.get(BuilderItems.CONTENT.get()))) return false;
        return !e.paper().equals(p.getOffhandItem().get(BuilderItems.CONTENT.get()));
    }

    /** Потерянная бумага — снова. null — не о чем. */
    @Nullable
    public static Component again(ServerPlayer p) {
        if (!lost(p)) return null;
        ItemHandlerHelper.giveItemToPlayer(p, stack(PapersData.get(p.server).home(p.getUUID()).paper()));
        return Component.translatable("vivacore.builder.again");
    }
}
